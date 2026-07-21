package com.josephhieu.auth_service.service.impl;

import com.josephhieu.auth_service.dto.response.RoleResponse;
import com.josephhieu.auth_service.entity.RoleEntity;
import com.josephhieu.auth_service.repository.RoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoleServiceImplTest {

    @Mock
    private RoleRepository roleRepository;

    @InjectMocks
    private RoleServiceImpl roleService;

    @Test
    void getAllRoles_Success_ShouldReturnRoleResponseList() {
        RoleEntity adminRole = RoleEntity.builder()
                .id(1L)
                .roleName("ROLE_ADMIN")
                .description("Quản trị viên hệ thống")
                .build();

        RoleEntity userRole = RoleEntity.builder()
                .id(2L)
                .roleName("ROLE_USER")
                .description("Người dùng thông thường")
                .build();

        List<RoleEntity> mockRoles = List.of(adminRole, userRole);

        when(roleRepository.findAll()).thenReturn(mockRoles);

        List<RoleResponse> result = roleService.getAllRoles();

        assertNotNull(result, "Danh sách kết quả không được phép null");
        assertEquals(2, result.size(), "Kích thước danh sách phải khớp với dữ liệu giả lập");

        RoleResponse firstResponse = result.get(0);
        assertEquals(1L, firstResponse.id());
        assertEquals("ROLE_ADMIN", firstResponse.roleName());
        assertEquals("Quản trị viên hệ thống", firstResponse.description());

        RoleResponse secondResponse = result.get(1);
        assertEquals(2L, secondResponse.id());
        assertEquals("ROLE_USER", secondResponse.roleName());
        assertEquals("Người dùng thông thường", secondResponse.description());

        verify(roleRepository, times(1)).findAll();
    }

    @Test
    void getAllRoles_EmptyDatabase_ShouldReturnEmptyList() {
        when(roleRepository.findAll()).thenReturn(Collections.emptyList());

        List<RoleResponse> result = roleService.getAllRoles();

        assertNotNull(result);
        assertTrue(result.isEmpty(), "Kết quả trả về phải là một danh sách trống");

        verify(roleRepository, times(1)).findAll();
    }
}