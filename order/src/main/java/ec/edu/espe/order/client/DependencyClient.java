package ec.edu.espe.order.client;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import ec.edu.espe.order.exception.BussinessException;
import ec.edu.espe.order.security.Caller;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.net.*;
import java.io.*;
import java.math.*;
import java.util.*;
@Component
public class DependencyClient {
    private final ObjectMapper mapper;
    private final String users, products;
    public DependencyClient(ObjectMapper mapper, @Value("${orders.users-url}") String users,
        @Value("${orders.products-url}") String products) {
        this.mapper=mapper; this.users=base(users); this.products=base(products);
    }
    private String base(String url) {
        URI uri=URI.create(url);
        if (!Set.of("http","https").contains(uri.getScheme()) || uri.getHost()==null || uri.getUserInfo()!=null
            || uri.getQuery()!=null || uri.getFragment()!=null) throw new IllegalArgumentException("URL de dependencia invalida");
        return url.replaceAll("/+$", "");
    }
    public Caller authenticate(String token, String correlation) {
        JsonNode n=get(users+"/api/v1/auth/me", token, correlation, true);
        try {
            UUID id=UUID.fromString(n.required("userId").asText());
            JsonNode r=n.required("roles");
            if (!r.isArray() || r.size()>20) throw new IllegalArgumentException();
            Set<String> roles=new HashSet<>();
            for (JsonNode role:r) { if (!role.isTextual() || role.asText().length()>40) throw new IllegalArgumentException(); roles.add(role.asText()); }
            return new Caller(id,Set.copyOf(roles));
        } catch (RuntimeException e) { throw error(HttpStatus.BAD_GATEWAY,"Identidad de dependencia invalida"); }
    }
    public record Product(UUID id, String sku, String name, BigDecimal price) {}
    public Product product(UUID id, String token, String correlation) {
        JsonNode n=get(products+"/api/v1/products/"+id, token, correlation, false);
        try {
            UUID actual=UUID.fromString(n.required("id").asText());
            if (!n.required("sku").isTextual() || !n.required("nombre").isTextual()) throw new IllegalArgumentException();
            String sku=n.required("sku").asText(), name=n.required("nombre").asText();
            JsonNode active=n.required("estado");
            if (!active.isBoolean()) throw new IllegalArgumentException();
            if (!active.booleanValue()) throw error(HttpStatus.UNPROCESSABLE_ENTITY,"Producto inactivo");
            BigDecimal price=new BigDecimal(n.required("precio_venta").asText()).setScale(2,RoundingMode.UNNECESSARY);
            if (!actual.equals(id) || sku.isBlank() || sku.length()>50 || name.isBlank() || name.length()>150
                || price.signum()<=0 || price.compareTo(new BigDecimal("999999999999.99"))>0) throw new IllegalArgumentException();
            return new Product(actual,sku,name,price);
        } catch (BussinessException e) { throw e; }
          catch (RuntimeException e) { throw error(HttpStatus.BAD_GATEWAY,"Producto de dependencia invalido"); }
    }
    private JsonNode get(String url,String token,String correlation,boolean auth) {
        HttpURLConnection connection=null;
        try {
            connection=(HttpURLConnection)URI.create(url).toURL().openConnection();
            connection.setConnectTimeout(1500); connection.setReadTimeout(2000); connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Authorization",token); connection.setRequestProperty("X-Request-Id",correlation);
            connection.setRequestProperty("Accept","application/json");
            int status=connection.getResponseCode();
            if (status==401 || status==403) throw error(HttpStatus.valueOf(status),"Credenciales o permisos rechazados");
            if (status==404 && !auth) throw error(HttpStatus.UNPROCESSABLE_ENTITY,"Referencia a producto inexistente");
            if (status==429 || status>=500) throw error(HttpStatus.SERVICE_UNAVAILABLE,"Dependencia no disponible");
            if (status!=200) throw error(HttpStatus.BAD_GATEWAY,"Respuesta inesperada de dependencia");
            String ct=connection.getContentType();
            if (ct==null || !ct.split(";",2)[0].trim().equalsIgnoreCase("application/json")) throw error(HttpStatus.BAD_GATEWAY,"Formato de dependencia invalido");
            try(InputStream stream=connection.getInputStream()) {
                byte[] bytes=stream.readNBytes(65537);
                if (bytes.length>65536) throw error(HttpStatus.BAD_GATEWAY,"Respuesta de dependencia demasiado grande");
                JsonNode result=mapper.readTree(bytes);
                if (result==null || !result.isObject()) throw error(HttpStatus.BAD_GATEWAY,"Respuesta de dependencia invalida");
                return result;
            }
        } catch (JsonProcessingException e) { throw error(HttpStatus.BAD_GATEWAY,"JSON de dependencia invalido"); }
          catch (IOException e) { throw error(HttpStatus.SERVICE_UNAVAILABLE,"Dependencia no disponible"); }
        finally { if(connection!=null) connection.disconnect(); }
    }
    private BussinessException error(HttpStatus status,String message) { return new BussinessException(status,message); }
}
