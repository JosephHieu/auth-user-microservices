package com.josephhieu.auth_service.dto.request;

import jakarta.validation.constraints.NotBlank;

public record RefreshRequest(

        @NotBlank(message = "FIELD_REQUIRED")
        String refreshToken
) {}
