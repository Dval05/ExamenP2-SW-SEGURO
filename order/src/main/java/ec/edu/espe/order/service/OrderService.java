package ec.edu.espe.order.service;
import ec.edu.espe.order.dto.*;
import org.springframework.data.domain.Page;
import java.util.UUID;
public interface OrderService {
    OrderResponse create(CreateOrderRequest request);
    Page<OrderResponse> findAll(int page, int size);
    OrderResponse findById(UUID id);
}
