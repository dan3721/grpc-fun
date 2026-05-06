package com.example.orders.api.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

@Value
@Builder
@Jacksonized
public class Money {

    @NotBlank
    String currency;

    @NotNull
    @PositiveOrZero
    Long amountMinorUnits;
}
