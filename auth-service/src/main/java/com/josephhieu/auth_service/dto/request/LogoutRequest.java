package com.josephhieu.auth_service.dto.request;

public record LogoutRequest(
        String accessToken,
        String refreshToken
) {}
