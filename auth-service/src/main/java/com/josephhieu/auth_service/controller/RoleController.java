package com.josephhieu.auth_service.controller;

import com.josephhieu.auth_service.common.dto.response.ApiResponse;
import com.josephhieu.auth_service.dto.response.RoleResponse;
import com.josephhieu.auth_service.service.RoleService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auth/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService roleService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<RoleResponse>> getAllRoles(HttpServletRequest httpServletRequest) {
        List<RoleResponse> roles = roleService.getAllRoles();
        return ApiResponse.success(
                roles,
                "Lấy danh mục các quyền hệ thống thành công!",
                httpServletRequest.getRequestURI()
        );
    }
}
