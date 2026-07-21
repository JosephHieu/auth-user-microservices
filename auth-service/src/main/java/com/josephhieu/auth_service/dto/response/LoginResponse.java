package com.josephhieu.auth_service.dto.response;

import java.util.List;

public record LoginResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInMs,
        List<String> roles
) {}