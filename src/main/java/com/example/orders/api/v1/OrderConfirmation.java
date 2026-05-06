package com.example.orders.api.v1;

import java.util.List;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

@Value
@Builder
@Jacksonized
public class OrderConfirmation {

    String orderId;
    String customerId;
    List<LineItemTotal> lineTotals;
    Money subtotal;
    Money tax;
    Money grandTotal;
    String estimatedDelivery;
}
