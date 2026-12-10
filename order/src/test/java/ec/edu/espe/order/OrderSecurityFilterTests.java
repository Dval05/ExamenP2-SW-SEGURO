package ec.edu.espe.order;
import ec.edu.espe.order.security.*;
import ec.edu.espe.order.client.DependencyClient;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.*;
import org.springframework.mock.web.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@ExtendWith(OutputCaptureExtension.class)
class OrderSecurityFilterTests {
    @Test void floodRejectedBeforeDependencyCall(CapturedOutput logs) throws Exception {
        var dep=mock(DependencyClient.class);
        when(dep.authenticate(anyString(),anyString())).thenReturn(new Caller(UUID.randomUUID(),Set.of("CLIENTE")));
        var filter=new OrderSecurityFilter(dep,2);
        for(int i=0;i<3;i++) {
            var request=new MockHttpServletRequest("GET","/api/v1/orders");request.setRemoteAddr("127.0.0.1");
            request.addHeader("Authorization","Bearer private-test-token");request.addHeader("X-Request-Id","flood-test");
            var response=new MockHttpServletResponse();filter.doFilter(request,response,new MockFilterChain());
            assertEquals(i==2?429:200,response.getStatus());
            if(i==2) assertEquals("60",response.getHeader("Retry-After"));
        }
        verify(dep,times(2)).authenticate(anyString(),anyString());
        assertTrue(logs.getOut().contains("status=429"));assertTrue(logs.getOut().contains("correlation=flood-test"));
        assertFalse(logs.getOut().contains("private-test-token"));
    }
    @Test void rejectedRequestsAuditedWithoutSecrets(CapturedOutput logs) throws Exception {
        var filter=new OrderSecurityFilter(mock(DependencyClient.class),120);
        var request=new MockHttpServletRequest("POST","/api/v1/orders");
        request.addHeader("X-Request-Id","corr-rejection");request.setContent("{\"password\":\"secret-body\"}".getBytes());
        var response=new MockHttpServletResponse();filter.doFilter(request,response,new MockFilterChain());
        assertEquals(401,response.getStatus());assertTrue(logs.getOut().contains("actor=anonymous"));
        assertTrue(logs.getOut().contains("status=401"));assertTrue(logs.getOut().contains("correlation=corr-rejection"));
        assertFalse(logs.getOut().contains("secret-body"));assertFalse(logs.getOut().contains("password"));
    }
}
