package ec.edu.espe.order.security;
import java.util.*;
public record Caller(UUID userId, Set<String> roles) {
    public boolean admin() { return roles.contains("ADMIN"); }
}
