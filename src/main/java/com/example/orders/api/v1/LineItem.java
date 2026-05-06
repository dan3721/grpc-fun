package com.example.orders.api.v1;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

@Value
@Builder
@Jacksonized
public class LineItem {

    @NotBlank
    String sku;

    String description;

    @NotNull
    @Min(1)
    Integer quantity;

    @NotNull
    @Valid
    Money unitPrice;
}
