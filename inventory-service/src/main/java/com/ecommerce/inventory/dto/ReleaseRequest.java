package com.ecommerce.inventory.dto;

import jakarta.validation.constraints.NotBlank;

public record ReleaseRequest(@NotBlank String orderId) {}
