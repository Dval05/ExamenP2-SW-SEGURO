package ec.edu.espe.order.security;
import ec.edu.espe.order.client.DependencyClient;
import ec.edu.espe.order.exception.BussinessException;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
@Component
public class OrderSecurityFilter extends OncePerRequestFilter {
    private static final Logger AUDIT=LoggerFactory.getLogger("orders.audit");
    private final DependencyClient dependencies;
    private final int limit;
    private final Map<String,Window> windows=new ConcurrentHashMap<>();
    private record Window(long minute,int count) {}
    public OrderSecurityFilter(DependencyClient dependencies,@Value("${orders.rate-limit}") int limit) { this.dependencies=dependencies; this.limit=limit; }
    @Override protected boolean shouldNotFilter(HttpServletRequest r) { return r.getRequestURI().equals("/actuator/health"); }
    private synchronized boolean allowed(String ip) {
        long minute=System.currentTimeMillis()/60000;
        windows.entrySet().removeIf(e->e.getValue().minute()!=minute);
        if(windows.size()>=10000 && !windows.containsKey(ip)) return false;
        Window w=windows.get(ip); int count=w==null?1:w.count()+1;
        windows.put(ip,new Window(minute,count)); return count<=limit;
    }
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws IOException,ServletException {
        String incoming=request.getHeader("X-Request-Id");
        String correlation=incoming!=null && incoming.matches("[A-Za-z0-9_-]{1,64}")?incoming:UUID.randomUUID().toString();
        request.setAttribute("correlation",correlation);
        response.setHeader("X-Request-Id",correlation); response.setHeader("Cache-Control","no-store");
        response.setHeader("X-Content-Type-Options","nosniff");
        try {
            if(!allowed(request.getRemoteAddr())) { response.setHeader("Retry-After","60"); reject(response,429); return; }
            String token=request.getHeader("Authorization");
            if(token==null || !token.matches("Bearer [A-Za-z0-9_.-]{1,4096}")) { response.setHeader("WWW-Authenticate","Bearer"); reject(response,401); return; }
            Caller caller=dependencies.authenticate(token,correlation);
            request.setAttribute("caller",caller);
            if(caller.roles().stream().noneMatch(Set.of("CLIENTE","ADMIN","OPERADOR")::contains)) { reject(response,403); return; }
            if(request.getMethod().equals("POST") && !caller.roles().contains("CLIENTE")) { reject(response,403); return; }
            if(!Set.of("GET","POST").contains(request.getMethod())) { reject(response,405); return; }
            if(request.getContentLengthLong()>32768) { reject(response,413); return; }
            byte[] body=request.getInputStream().readNBytes(32769);
            if(body.length>32768) { reject(response,413); return; }
            HttpServletRequestWrapper wrapped=new HttpServletRequestWrapper(request) {
                @Override public ServletInputStream getInputStream() {
                    ByteArrayInputStream in=new ByteArrayInputStream(body);
                    return new ServletInputStream() {
                        public int read() { return in.read(); }
                        public boolean isFinished() { return in.available()==0; }
                        public boolean isReady() { return true; }
                        public void setReadListener(ReadListener listener) { throw new UnsupportedOperationException(); }
                    };
                }
                @Override public BufferedReader getReader() { return new BufferedReader(new InputStreamReader(getInputStream(),java.nio.charset.StandardCharsets.UTF_8)); }
            };
            chain.doFilter(wrapped,response);
        } catch(BussinessException e) { reject(response,e.getStatus().value()); }
        finally {
            Caller caller=(Caller)request.getAttribute("caller");
            AUDIT.info("event=request correlation={} actor={} method={} resource=orders order={} status={}",correlation,
                caller==null?"anonymous":caller.userId(),request.getMethod().replaceAll("[^A-Z]",""),request.getAttribute("orderId"),response.getStatus());
        }
    }
    private void reject(HttpServletResponse r,int status) throws IOException {
        r.setStatus(status); r.setContentType("application/json"); r.getWriter().write("{\"status\":"+status+",\"message\":\"Solicitud rechazada\"}");
    }
}
