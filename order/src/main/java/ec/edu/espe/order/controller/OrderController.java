package ec.edu.espe.order.controller;
import ec.edu.espe.order.dto.*;
import ec.edu.espe.order.service.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Validated
public class OrderController {
    private final OrderService service;
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request) { return service.create(request); }
    @GetMapping
    public Page<OrderResponse> findAll(@RequestParam(defaultValue="0") @Min(0) @Max(10000) int page,
        @RequestParam(defaultValue="20") @Min(1) @Max(50) int size) { return service.findAll(page,size); }
    @GetMapping("/{id}")
    public OrderResponse findById(@PathVariable UUID id) { return service.findById(id); }
}
