package com.josephhieu.auth_service.dto.request;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "FIELD_REQUIRED")
        String username,

        @NotBlank(message = "FIELD_REQUIRED")
        String password
) {}