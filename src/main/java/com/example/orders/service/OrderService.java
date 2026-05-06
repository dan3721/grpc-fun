package com.example.orders.service;

import com.example.orders.api.v1.LineItem;
import com.example.orders.api.v1.LineItemTotal;
import com.example.orders.api.v1.Money;
import com.example.orders.api.v1.OrderConfirmation;
import com.example.orders.api.v1.OrderRequest;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Canonical, transport-agnostic business logic for placing an order.
 * Both the REST controller and the gRPC service ultimately delegate here.
 */
@Service
@Slf4j
public class OrderService {

    /** Flat tax rate applied to every order, expressed in basis points (825 = 8.25%). */
    private static final long TAX_RATE_BASIS_POINTS = 825L;

    private static final int BASIS_POINT_DENOMINATOR = 10_000;

    private static final int DELIVERY_BUSINESS_DAYS = 3;

    public OrderConfirmation placeOrder(OrderRequest request) {
        log.info("Placing order for customer={} items={}",
                request.getCustomerId(), request.getItems().size());

        String currency = request.getItems().get(0).getUnitPrice().getCurrency();
        validateSingleCurrency(request.getItems(), currency);

        List<LineItemTotal> lineTotals = request.getItems().stream()
                .map(item -> LineItemTotal.builder()
                        .sku(item.getSku())
                        .quantity(item.getQuantity())
                        .lineTotal(money(currency,
                                (long) item.getQuantity() * item.getUnitPrice().getAmountMinorUnits()))
                        .build())
                .toList();

        long subtotalMinor = lineTotals.stream()
                .mapToLong(t -> t.getLineTotal().getAmountMinorUnits())
                .sum();

        long taxMinor = Math.round(((double) subtotalMinor * TAX_RATE_BASIS_POINTS) / BASIS_POINT_DENOMINATOR);
        long grandTotalMinor = subtotalMinor + taxMinor;

        return OrderConfirmation.builder()
                .orderId(UUID.randomUUID().toString())
                .customerId(request.getCustomerId())
                .lineTotals(lineTotals)
                .subtotal(money(currency, subtotalMinor))
                .tax(money(currency, taxMinor))
                .grandTotal(money(currency, grandTotalMinor))
                .estimatedDelivery(computeEta().format(DateTimeFormatter.ISO_LOCAL_DATE))
                .build();
    }

    private static void validateSingleCurrency(List<LineItem> items, String currency) {
        boolean mixed = items.stream().anyMatch(i -> !currency.equals(i.getUnitPrice().getCurrency()));
        if (mixed) {
            throw new IllegalArgumentException("All line items must use the same currency");
        }
    }

    private static Money money(String currency, long amountMinorUnits) {
        return Money.builder().currency(currency).amountMinorUnits(amountMinorUnits).build();
    }

    private static LocalDate computeEta() {
        LocalDate eta = LocalDate.now();
        int added = 0;
        while (added < DELIVERY_BUSINESS_DAYS) {
            eta = eta.plusDays(1);
            DayOfWeek dow = eta.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                added++;
            }
        }
        return eta;
    }
}
