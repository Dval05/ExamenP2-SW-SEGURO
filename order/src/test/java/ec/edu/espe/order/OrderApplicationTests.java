package ec.edu.espe.order;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.core.io.FileSystemResource;
import org.testcontainers.containers.MySQLContainer;
import java.net.*;
import java.net.http.*;
import java.sql.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderApplicationTests {
    static final String A="11111111-1111-4111-8111-111111111111", B="22222222-2222-4222-8222-222222222222";
    static final String P="aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
    static final ObjectMapper JSON=new ObjectMapper();
    static final MySQLContainer<?> DB=new MySQLContainer<>("mysql:8.4").withDatabaseName("order_db")
        .withUsername("order_app").withPassword("DemoTest_2026!");
    static HttpServer mock;
    static volatile int authStatus=200, productStatus=200, delay=0;
    static volatile String productOverride=null, authOverride=null;
    static volatile String price="25.90";
    static volatile String forwardedId;
    @LocalServerPort int port;
    final HttpClient http=HttpClient.newHttpClient();
    @DynamicPropertySource static void configure(DynamicPropertyRegistry r) throws Exception {
        DB.start();
        try(Connection c=root()) {
            ScriptUtils.executeSqlScript(c,new FileSystemResource("db/001-schema.sql"));
            ScriptUtils.executeSqlScript(c,new FileSystemResource("db/002-permissions.sql"));
        }
        mock=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        mock.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(task->{Thread t=new Thread(task);t.setDaemon(true);return t;}));
        mock.createContext("/api/v1/auth/me",e->{
            String token=e.getRequestHeaders().getFirst("Authorization");
            int status=Set.of("Bearer client-a","Bearer client-b","Bearer admin","Bearer operator","Bearer no-role").contains(token)?authStatus:401;
            String id="Bearer client-b".equals(token)?B:A;
            String role="Bearer admin".equals(token)?"ADMIN":"Bearer operator".equals(token)?"OPERADOR":"Bearer no-role".equals(token)?"UNKNOWN":"CLIENTE";
            send(e,status,authOverride==null?"{\"userId\":\""+id+"\",\"roles\":[\""+role+"\"]}":authOverride);
        });
        mock.createContext("/api/v1/products/",e->{
            forwardedId=e.getRequestHeaders().getFirst("X-Request-Id");
            if(delay>0) try {Thread.sleep(delay);} catch(InterruptedException ex) {Thread.currentThread().interrupt();}
            String body="{\"id\":\""+P+"\",\"sku\":\"PROD-002\",\"nombre\":\"Mouse\",\"estado\":true,\"precio_venta\":\""+price+"\"}";
            send(e,productStatus,productOverride==null?body:productOverride);
        }); mock.start();
        r.add("spring.datasource.url",DB::getJdbcUrl); r.add("spring.datasource.username",DB::getUsername);r.add("spring.datasource.password",DB::getPassword);
        r.add("orders.users-url",()->"http://127.0.0.1:"+mock.getAddress().getPort());
        r.add("orders.products-url",()->"http://127.0.0.1:"+mock.getAddress().getPort());
        r.add("orders.rate-limit",()->10000);
    }
    static Connection root() throws SQLException {return DriverManager.getConnection(DB.getJdbcUrl(),"root",DB.getPassword());}
    static void send(HttpExchange e,int status,String body) throws java.io.IOException {
        e.getResponseHeaders().set("Content-Type","application/json");byte[] data=body.getBytes(StandardCharsets.UTF_8);
        e.sendResponseHeaders(status,data.length);try(var out=e.getResponseBody()){out.write(data);}
    }
    @BeforeEach void reset() throws Exception {
        authStatus=200;productStatus=200;delay=0;productOverride=null;authOverride=null;price="25.90";
        try(Connection c=root();Statement s=c.createStatement()) {
            s.execute("DROP TRIGGER IF EXISTS fail_audit");s.executeUpdate("DELETE FROM order_audit");s.executeUpdate("DELETE FROM order_items");s.executeUpdate("DELETE FROM orders");
        }
    }
    @AfterAll static void stop(){if(mock!=null)mock.stop(0);DB.stop();}
    String payload(){return "{\"items\":[{\"productId\":\""+P+"\",\"quantity\":2}]}";}
    HttpResponse<String> request(String method,String path,String token,String body,String correlation) throws Exception {
        var b=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/v1/orders"+path)).header("Content-Type","application/json");
        if(token!=null)b.header("Authorization","Bearer "+token); if(correlation!=null)b.header("X-Request-Id",correlation);
        return http.send(b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
    long count(String table) throws Exception {try(Connection c=root();Statement s=c.createStatement();ResultSet rs=s.executeQuery("SELECT COUNT(*) FROM "+table)){rs.next();return rs.getLong(1);}}
    List<Long> snapshot() throws Exception {return List.of(count("orders"),count("order_items"),count("order_audit"));}
    HttpResponse<String> rejected(int expected,String method,String path,String token,String body) throws Exception {
        var before=snapshot();var response=request(method,path,token,body,null);assertEquals(expected,response.statusCode(),response.body());assertEquals(before,snapshot(),"El rechazo no debe alterar ninguna tabla");return response;
    }
    String create() throws Exception {var r=request("POST","","client-a",payload(),"test-create");assertEquals(201,r.statusCode(),r.body());return JSON.readTree(r.body()).get("id").asText();}
    @Test void validCreationAndDecimalSnapshot() throws Exception {
        String id=create();assertEquals(List.of(1L,1L,1L),snapshot());
        JsonNode n=JSON.readTree(request("GET","/"+id,"client-a",null,null).body());
        assertEquals(A,n.get("userId").asText());assertEquals("51.8",n.get("total").asText());
        price="99.99";n=JSON.readTree(request("GET","/"+id,"client-a",null,null).body());
        assertEquals("25.9",n.get("items").get(0).get("unitPrice").asText());
    }
    @Test void missingCredentials() throws Exception {rejected(401,"POST","",null,payload());}
    @Test void forgedOrExpiredToken() throws Exception {rejected(401,"POST","","forged.token",payload());}
    @Test void revokedUser() throws Exception {authStatus=401;rejected(401,"POST","","client-a",payload());}
    @Test void untrustedIdentityResponse() throws Exception {authOverride="{\"userId\":\"invalid\",\"roles\":[]}";rejected(502,"POST","","client-a",payload());}
    @Test void roleNotAllowed() throws Exception {rejected(403,"POST","","no-role",payload());}
    @Test void adminCannotCreate() throws Exception {rejected(403,"POST","","admin",payload());}
    @Test void operatorCannotCreate() throws Exception {rejected(403,"POST","","operator",payload());}
    @Test void otherOwnerCannotRead() throws Exception {String id=create();rejected(404,"GET","/"+id,"client-b",null);}
    @Test void adminCanReadAndList() throws Exception {String id=create();assertEquals(200,request("GET","/"+id,"admin",null,null).statusCode());assertEquals(1,JSON.readTree(request("GET","","admin",null,null).body()).get("totalElements").asInt());}
    @Test void listFiltersOwner() throws Exception {create();assertEquals(0,JSON.readTree(request("GET","","client-b",null,null).body()).get("totalElements").asInt());}
    @Test void ownerCannotBeInjected() throws Exception {rejected(400,"POST","","client-a",payload().replace("{\"items\"","{\"userId\":\""+B+"\",\"items\""));}
    @Test void priceCannotBeInjected() throws Exception {rejected(400,"POST","","client-a",payload().replace("\"quantity\":2","\"quantity\":2,\"unitPrice\":0.01"));}
    @Test void emptyItems() throws Exception {rejected(400,"POST","","client-a","{\"items\":[]}");}
    @Test void nullItem() throws Exception {rejected(400,"POST","","client-a","{\"items\":[null]}");}
    @Test void invalidQuantity() throws Exception {rejected(400,"POST","","client-a",payload().replace("quantity\":2","quantity\":0"));}
    @Test void excessiveQuantity() throws Exception {rejected(400,"POST","","client-a",payload().replace("quantity\":2","quantity\":101"));}
    @Test void fractionQuantity() throws Exception {rejected(400,"POST","","client-a",payload().replace("quantity\":2","quantity\":1.5"));}
    @Test void invalidUuid() throws Exception {rejected(400,"POST","","client-a",payload().replace(P,"not-uuid"));}
    @Test void longObservations() throws Exception {rejected(400,"POST","","client-a","{\"observations\":\""+"a".repeat(501)+"\",\"items\":[{\"productId\":\""+P+"\",\"quantity\":1}]}");}
    @Test void duplicateProducts() throws Exception {String item="{\"productId\":\""+P+"\",\"quantity\":1}";rejected(409,"POST","","client-a","{\"items\":["+item+","+item+"]}");}
    @Test void invalidProductReference() throws Exception {productStatus=404;rejected(422,"POST","","client-a",payload());}
    @Test void unavailableProducts() throws Exception {productStatus=503;rejected(503,"POST","","client-a",payload());}
    @Test void unavailableUsers() throws Exception {authStatus=503;rejected(503,"POST","","client-a",payload());}
    @Test void malformedProductResponse() throws Exception {productOverride="{\"id\":\""+P+"\"}";rejected(502,"POST","","client-a",payload());}
    @Test void wrongProductIdentity() throws Exception {productOverride="{\"id\":\""+B+"\",\"sku\":\"X\",\"nombre\":\"Mouse\",\"estado\":true,\"precio_venta\":\"1.00\"}";rejected(502,"POST","","client-a",payload());}
    @Test void inactiveProduct() throws Exception {productOverride="{\"id\":\""+P+"\",\"sku\":\"X\",\"nombre\":\"Mouse\",\"estado\":false,\"precio_venta\":\"1.00\"}";rejected(422,"POST","","client-a",payload());}
    @Test void nonDecimalProductPrice() throws Exception {price="NaN";rejected(502,"POST","","client-a",payload());}
    @Test void timeoutFailsClosed() throws Exception {delay=2500;rejected(503,"POST","","client-a",payload());}
    @Test void oversizedPayload() throws Exception {rejected(413,"POST","","client-a"," ".repeat(32769));}
    @Test void boundedPage() throws Exception {rejected(400,"GET","?size=1000","client-a",null);rejected(400,"GET","?page=-1","client-a",null);}
    @Test void writeMethodsDisabled() throws Exception {String id=create();rejected(405,"DELETE","/"+id,"admin",null);}
    @Test void correlationAndAppendOnlyAudit() throws Exception {
        var r=request("POST","","client-a",payload(),"corr-123");assertEquals(201,r.statusCode());assertEquals("corr-123",r.headers().firstValue("X-Request-Id").orElseThrow());assertEquals("corr-123",forwardedId);
        try(Connection c=root();Statement s=c.createStatement();ResultSet rs=s.executeQuery("SELECT actor_id,correlation_id,event_type FROM order_audit")) {
            assertTrue(rs.next());assertEquals(A,rs.getString(1));assertEquals("corr-123",rs.getString(2));assertEquals("ORDER_CREATED",rs.getString(3));
        }
        try(Connection c=DriverManager.getConnection(DB.getJdbcUrl(),DB.getUsername(),DB.getPassword());Statement s=c.createStatement()) {
            assertThrows(SQLException.class,()->s.executeUpdate("DELETE FROM order_audit"));
            assertThrows(SQLException.class,()->s.execute("CREATE TABLE forbidden(id INT)"));
        }
        assertEquals(List.of(1L,1L,1L),snapshot());
    }
    @Test void correlationSanitizedAndNoSensitiveErrors() throws Exception {
        var r=request("POST","","forged.token",payload(),"unsafe value");assertEquals(401,r.statusCode());assertTrue(r.headers().firstValue("X-Request-Id").orElseThrow().matches("[a-f0-9-]{36}"));
        assertFalse(r.body().contains("forged.token"));assertFalse(r.body().contains("SQLException"));assertEquals("no-store",r.headers().firstValue("Cache-Control").orElseThrow());assertEquals(List.of(0L,0L,0L),snapshot());
    }
    @Test void rollbackAfterOrderAndItemsWereInserted() throws Exception {
        try(Connection c=root();Statement s=c.createStatement()) {s.execute("CREATE TRIGGER fail_audit BEFORE INSERT ON order_audit FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='injected failure after items'");}
        rejected(500,"POST","","client-a",payload());assertEquals(List.of(0L,0L,0L),snapshot());
    }
    @Test void directDatabaseConstraints() throws Exception {
        String id=create();
        try(Connection c=root();Statement s=c.createStatement()) {
            var before=snapshot();
            assertThrows(SQLException.class,()->s.executeUpdate("UPDATE order_items SET quantity=0 WHERE order_id='"+id+"'")); assertEquals(before,snapshot());
            assertThrows(SQLException.class,()->s.executeUpdate("UPDATE order_items SET subtotal=1 WHERE order_id='"+id+"'"));assertEquals(before,snapshot());
            assertThrows(SQLException.class,()->s.executeUpdate("UPDATE orders SET total=-1 WHERE id='"+id+"'"));assertEquals(before,snapshot());
            assertThrows(SQLException.class,()->s.executeUpdate("UPDATE orders SET user_id=NULL WHERE id='"+id+"'"));assertEquals(before,snapshot());
            assertThrows(SQLException.class,()->s.executeUpdate("UPDATE order_items SET order_id='"+B+"' WHERE order_id='"+id+"'"));assertEquals(before,snapshot());
            assertThrows(SQLException.class,()->s.executeUpdate("INSERT INTO order_items SELECT '"+B+"',order_id,product_id,product_name,product_sku,unit_price,quantity,subtotal FROM order_items WHERE order_id='"+id+"'"));assertEquals(before,snapshot());
        }
    }
    @Test void tooManyItems() throws Exception {
        String item="{\"productId\":\""+P+"\",\"quantity\":1}";
        rejected(400,"POST","","client-a","{\"items\":["+String.join(",",Collections.nCopies(21,item))+"]}");
    }
    @Test void numericStringQuantityRejected() throws Exception {
        rejected(400,"POST","","client-a",payload().replace("quantity\":2","quantity\":\"2\""));
    }
    @Test void nullProductNameRejected() throws Exception {
        productOverride="{\"id\":\""+P+"\",\"sku\":\"X\",\"nombre\":null,\"estado\":true,\"precio_venta\":\"1.00\"}";
        rejected(502,"POST","","client-a",payload());
    }
    @Test void duplicateJsonKeysRejected() throws Exception {
        rejected(400,"POST","","client-a",payload().replace("quantity\":2","quantity\":0,\"quantity\":2"));
    }
    @Test void successfulReadCannotBeCached() throws Exception {
        String id=create();var r=request("GET","/"+id,"client-a",null,null);
        assertEquals(200,r.statusCode());assertEquals("no-store",r.headers().firstValue("Cache-Control").orElseThrow());
    }

    @Test void syntacticallyMalformedDependencyJson() throws Exception {
        productOverride="{invalid-json";rejected(502,"POST","","client-a",payload());
    }

}
