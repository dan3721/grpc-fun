package com.example.orders.api.v1;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

@Value
@Builder
@Jacksonized
public class OrderRequest {

    @NotBlank
    String customerId;

    @NotEmpty
    @Valid
    List<LineItem> items;

    @NotNull
    @Valid
    Address shippingAddress;
}
