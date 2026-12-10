package ec.edu.espe.order.service.impl;
import ec.edu.espe.order.dto.*;
import ec.edu.espe.order.entity.*;
import ec.edu.espe.order.exception.BussinessException;
import ec.edu.espe.order.repository.OrderRepository;
import ec.edu.espe.order.service.OrderService;
import ec.edu.espe.order.service.OrderPricing;
import ec.edu.espe.order.client.DependencyClient;
import ec.edu.espe.order.security.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.util.*;
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    private final OrderRepository repository;
    private final DependencyClient dependencies;
    private final RequestIdentity identity;
    private final JdbcTemplate jdbc;
    private final OrderPricing pricing;
    @Override @Transactional(timeout=10)
    public OrderResponse create(CreateOrderRequest request) {
        Caller caller=identity.caller();
        if(!caller.roles().contains("CLIENTE")) throw new BussinessException(HttpStatus.FORBIDDEN,"Rol no autorizado");
        Set<UUID> seen=new HashSet<>();
        Order order=new Order(); order.setUserId(caller.userId()); order.setObservations(request.getObservations());
        for(CreateOrderItemRequest input:request.getItems()) {
            if(!seen.add(input.getProductId())) throw new BussinessException(HttpStatus.CONFLICT,"Producto duplicado");
            var product=dependencies.product(input.getProductId(),identity.token(),identity.correlation());
            OrderItem item = pricing.snapshot(product, input.getQuantity());
            order.addItem(item);
        }
        BigDecimal total = pricing.total(order.getItems());
        order.setTotal(total);
        Order saved=repository.saveAndFlush(order);
        jdbc.update("INSERT INTO order_audit (order_id, actor_id, correlation_id, event_type, total) VALUES (?,?,?,?,?)",
            saved.getId().toString(),caller.userId().toString(),identity.correlation(),"ORDER_CREATED",total);
        identity.order(saved.getId());
        return toResponse(saved);
    }
    @Override @Transactional(readOnly=true)
    public Page<OrderResponse> findAll(int page,int size) {
        Caller caller=identity.caller();
        Pageable pageable=PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"createdAt"));
        return (caller.admin()?repository.findByDeletedAtIsNull(pageable):repository.findByUserIdAndDeletedAtIsNull(caller.userId(),pageable)).map(this::toResponse);
    }
    @Override @Transactional(readOnly=true)
    public OrderResponse findById(UUID id) {
        Caller caller=identity.caller();
        Order order=repository.findByIdAndDeletedAtIsNull(id).orElseThrow(()->new BussinessException(HttpStatus.NOT_FOUND,"Orden no encontrada"));
        if(!caller.admin() && !caller.userId().equals(order.getUserId())) throw new BussinessException(HttpStatus.NOT_FOUND,"Orden no encontrada");
        identity.order(id); return toResponse(order);
    }
    // Convert persisted domain data into the public response contract.
    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(i -> OrderItemResponse.builder()
                        .id(i.getId())
                        .productId(i.getProductId())
                        .productSku(i.getProductSku())
                        .productName(i.getProductName())
                        .unitPrice(i.getUnitPrice())
                        .quantity(i.getQuantity())
                        .subtotal(i.getSubtotal())
                        .build())
                .toList();
        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .status(order.getStatus())
                .observations(order.getObservations())
                .total(order.getTotal())
                .version(order.getVersion())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .items(items)
                .build();
    }

}
