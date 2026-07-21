package com.josephhieu.auth_service.dto.response;

public record RoleResponse(
        Long id,
        String roleName,
        String description) {}
