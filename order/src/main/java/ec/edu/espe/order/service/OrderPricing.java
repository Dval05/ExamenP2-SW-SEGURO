package ec.edu.espe.order.service;

import ec.edu.espe.order.client.DependencyClient.Product;
import ec.edu.espe.order.entity.OrderItem;
import ec.edu.espe.order.exception.BussinessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Monetary rules and immutable catalog snapshots used when placing an order. */
@Component
public class OrderPricing {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");

    public OrderItem snapshot(Product product, int quantity) {
        if (quantity < 1 || quantity > 100) {
            throw new BussinessException(HttpStatus.BAD_REQUEST, "Cantidad fuera de limite");
        }
        OrderItem item = new OrderItem();
        item.setProductId(product.id());
        item.setProductSku(product.sku());
        item.setProductName(product.name());
        item.setUnitPrice(product.price());
        item.setQuantity(quantity);
        item.setSubtotal(checked(product.price().multiply(BigDecimal.valueOf(quantity))));
        return item;
    }

    public BigDecimal total(List<OrderItem> items) {
        return checked(items.stream()
                .map(OrderItem::getSubtotal)
                .reduce(new BigDecimal("0.00"), BigDecimal::add));
    }

    private BigDecimal checked(BigDecimal amount) {
        BigDecimal result = amount.setScale(2, RoundingMode.UNNECESSARY);
        if (result.signum() <= 0 || result.compareTo(MAX_AMOUNT) > 0) {
            throw new BussinessException(HttpStatus.UNPROCESSABLE_ENTITY, "Total fuera de limite");
        }
        return result;
    }
}
