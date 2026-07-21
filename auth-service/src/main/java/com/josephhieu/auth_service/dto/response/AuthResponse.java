package com.josephhieu.auth_service.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record AuthResponse(
        UUID id,
        String username,
        String fullname,
        Integer age,
        LocalDateTime createdAt
) {}
