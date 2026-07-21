package com.josephhieu.user_service.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record UserUpdateRequest(

        @NotBlank(message = "Họ và tên không được để trống")
        String fullname,

        @Min(value = 1, message = "Tuổi không hợp lệ")
        @Max(value = 120, message = "Tuổi không hợp lệ")
        Integer age
) {}
