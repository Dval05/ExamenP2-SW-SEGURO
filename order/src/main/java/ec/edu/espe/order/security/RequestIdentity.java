package ec.edu.espe.order.security;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
@Component
@RequiredArgsConstructor
public class RequestIdentity {
    private final HttpServletRequest request;
    public Caller caller() { return (Caller)request.getAttribute("caller"); }
    public String token() { return request.getHeader("Authorization"); }
    public String correlation() { return (String)request.getAttribute("correlation"); }
    public void order(Object id) { request.setAttribute("orderId", id.toString()); }
}
