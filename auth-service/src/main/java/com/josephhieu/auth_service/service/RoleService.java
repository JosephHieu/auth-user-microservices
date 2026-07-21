package com.josephhieu.auth_service.service;

import com.josephhieu.auth_service.dto.response.RoleResponse;

import java.util.List;

public interface RoleService {
    List<RoleResponse> getAllRoles();
}
