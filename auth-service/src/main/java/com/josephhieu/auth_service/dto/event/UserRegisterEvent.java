package com.josephhieu.auth_service.dto.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserRegisterEvent(
        UUID userId,
        String username,
        String fullname,
        Integer age,
        LocalDateTime createdAt
) {}
