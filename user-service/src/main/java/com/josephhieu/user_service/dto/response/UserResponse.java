package com.josephhieu.user_service.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String username,
        String fullname,
        Integer age,
        LocalDateTime createAt,
        LocalDateTime updateAt
) {}
