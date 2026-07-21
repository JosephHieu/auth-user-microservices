package com.josephhieu.user_service.dto.event;

import java.util.UUID;

public record UserDeleteEvent(
        UUID userId,
        String username
) {}
