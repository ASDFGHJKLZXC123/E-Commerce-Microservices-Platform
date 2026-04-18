package com.ecommerce.inventory.dto;

import jakarta.validation.constraints.NotBlank;

public record AdjustRequest(@NotBlank String sku, int delta, String reason, String referenceId) {}
