package com.josephhieu.auth_service.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserCreationRequest(

        @NotBlank(message = "FIELD_REQUIRED")
        @Size(min = 4, message = "INVALID_USERNAME")
        String username,

        @NotBlank(message = "FIELD_REQUIRED")
        @Size(min = 8, message = "INVALID_PASSWORD")
        String password,

        @NotBlank(message = "FIELD_REQUIRED")
        String fullname,

        @NotNull(message = "FIELD_REQUIRED")
        @Min(value = 18, message = "AGE_NOT_VALID")
        Integer age
) {}
