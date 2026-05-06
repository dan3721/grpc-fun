package com.example.orders.api.v1;

import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

@Value
@Builder
@Jacksonized
public class LineItemTotal {

    String sku;
    Integer quantity;
    Money lineTotal;
}
