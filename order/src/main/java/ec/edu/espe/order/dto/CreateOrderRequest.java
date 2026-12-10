package ec.edu.espe.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


import java.util.List;
import java.util.UUID;

@Setter
@Getter
@NoArgsConstructor
public class CreateOrderRequest {


    @Size(max = 500)
    private String observations;

    @NotEmpty
    @Size(max = 20)
    private List<@NotNull @Valid CreateOrderItemRequest> items;
}
