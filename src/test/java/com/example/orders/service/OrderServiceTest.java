package com.example.orders.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.orders.api.v1.Address;
import com.example.orders.api.v1.LineItem;
import com.example.orders.api.v1.Money;
import com.example.orders.api.v1.OrderConfirmation;
import com.example.orders.api.v1.OrderRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderServiceTest {

    private final OrderService service = new OrderService();

    @Test
    void computesSubtotalTaxAndGrandTotal() {
        OrderRequest request = OrderRequest.builder()
                .customerId("cust-1")
                .shippingAddress(usAddress())
                .items(List.of(
                        line("SKU-A", 2, 1_000L),
                        line("SKU-B", 1, 5_000L)))
                .build();

        OrderConfirmation result = service.placeOrder(request);

        assertThat(result.getOrderId()).isNotBlank();
        assertThat(result.getCustomerId()).isEqualTo("cust-1");
        assertThat(result.getLineTotals()).hasSize(2);
        assertThat(result.getLineTotals().get(0).getLineTotal().getAmountMinorUnits()).isEqualTo(2_000L);
        assertThat(result.getLineTotals().get(1).getLineTotal().getAmountMinorUnits()).isEqualTo(5_000L);
        assertThat(result.getSubtotal().getAmountMinorUnits()).isEqualTo(7_000L);
        // 8.25% of 7000 minor units = 577.5 -> rounds to 578
        assertThat(result.getTax().getAmountMinorUnits()).isEqualTo(578L);
        assertThat(result.getGrandTotal().getAmountMinorUnits()).isEqualTo(7_578L);
        assertThat(result.getSubtotal().getCurrency()).isEqualTo("USD");
        assertThat(result.getEstimatedDelivery()).matches("\\d{4}-\\d{2}-\\d{2}");
    }

    @Test
    void rejectsMixedCurrencies() {
        OrderRequest request = OrderRequest.builder()
                .customerId("cust-1")
                .shippingAddress(usAddress())
                .items(List.of(
                        line("SKU-A", 1, 1_000L, "USD"),
                        line("SKU-B", 1, 1_000L, "EUR")))
                .build();

        assertThatThrownBy(() -> service.placeOrder(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency");
    }

    private static LineItem line(String sku, int qty, long unitMinor) {
        return line(sku, qty, unitMinor, "USD");
    }

    private static LineItem line(String sku, int qty, long unitMinor, String currency) {
        return LineItem.builder()
                .sku(sku)
                .description(sku + " description")
                .quantity(qty)
                .unitPrice(Money.builder().currency(currency).amountMinorUnits(unitMinor).build())
                .build();
    }

    private static Address usAddress() {
        return Address.builder()
                .line1("1 Main St")
                .city("Springfield")
                .region("IL")
                .postalCode("62701")
                .country("US")
                .build();
    }
}
