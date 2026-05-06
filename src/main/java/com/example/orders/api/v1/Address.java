package com.example.orders.api.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

@Value
@Builder
@Jacksonized
public class Address {

    @NotBlank
    String line1;

    String line2;

    @NotBlank
    String city;

    @NotBlank
    String region;

    @NotBlank
    String postalCode;

    @NotBlank
    @Size(min = 2, max = 2)
    String country;
}
