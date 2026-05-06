package com.example.orders.rest.v1;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.orders.api.v1.Address;
import com.example.orders.api.v1.LineItem;
import com.example.orders.api.v1.Money;
import com.example.orders.api.v1.OrderRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "spring.grpc.server.port=0")
@AutoConfigureMockMvc
class OrderRestControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void placeOrderViaRest() throws Exception {
        OrderRequest body = OrderRequest.builder()
                .customerId("cust-42")
                .shippingAddress(Address.builder()
                        .line1("221B Baker St")
                        .city("London")
                        .region("LDN")
                        .postalCode("NW16XE")
                        .country("GB")
                        .build())
                .items(List.of(LineItem.builder()
                        .sku("SKU-1")
                        .description("Widget")
                        .quantity(3)
                        .unitPrice(Money.builder().currency("USD").amountMinorUnits(1_500L).build())
                        .build()))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(matchesPattern("[0-9a-f-]{36}")))
                .andExpect(jsonPath("$.customerId").value("cust-42"))
                .andExpect(jsonPath("$.subtotal.amountMinorUnits").value(4_500))
                .andExpect(jsonPath("$.tax.amountMinorUnits").value(371))
                .andExpect(jsonPath("$.grandTotal.amountMinorUnits").value(4_871));
    }
}
