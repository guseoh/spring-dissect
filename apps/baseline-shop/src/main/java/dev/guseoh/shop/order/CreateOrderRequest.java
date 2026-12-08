package dev.guseoh.shop.order;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record CreateOrderRequest(
        @NotNull Long customerId,
        @NotEmpty @Size(max = 20) List<@NotNull @Valid Line> items) {

    record Line(@NotNull Long productId, @NotNull @Min(1) @Max(100) Integer quantity) {
    }
}
