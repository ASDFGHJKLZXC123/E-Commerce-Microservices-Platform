package com.ecommerce.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class PasswordResetRequest {

    public record ResetRequest(@NotBlank @Email String email) {}

    public record Reset(@NotBlank String token,
                        @NotBlank @Size(min = 8, max = 100) String newPassword) {}

    private PasswordResetRequest() {}
}
