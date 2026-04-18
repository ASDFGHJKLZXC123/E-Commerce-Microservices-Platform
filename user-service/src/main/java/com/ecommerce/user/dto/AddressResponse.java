package com.ecommerce.user.dto;

import com.ecommerce.user.domain.Address;

import java.util.UUID;

public record AddressResponse(
        UUID id,
        String line1,
        String line2,
        String city,
        String state,
        String postalCode,
        String country,
        boolean isDefault) {

    public static AddressResponse from(Address a) {
        return new AddressResponse(a.getId(), a.getLine1(), a.getLine2(), a.getCity(),
                a.getState(), a.getPostalCode(), a.getCountry(), a.isDefault());
    }
}
