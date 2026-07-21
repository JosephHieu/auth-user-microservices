package com.josephhieu.user_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.user_service.common.dto.response.PageResponse;
import com.josephhieu.user_service.dto.request.UserUpdateRequest;
import com.josephhieu.user_service.dto.response.UserResponse;
import com.josephhieu.user_service.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {UserController.class, UserControllerTest.SimpleTestSecurityConfig.class})
@AutoConfigureMockMvc
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserService userService;

    private UserResponse sampleUserResponse;
    private UserUpdateRequest validUpdateRequest;

    @Configuration
    @EnableMethodSecurity
    static class SimpleTestSecurityConfig {
        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http
                    .csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
    }

    @BeforeEach
    void setUp() {
        sampleUserResponse = new UserResponse(
                UUID.randomUUID(),
                "josephhieu",
                "Nguyen Hoang Hieu",
                22,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
        validUpdateRequest = new UserUpdateRequest("Nguyen Hoang Hieu", 25);
    }

    @Test
    @DisplayName("Get All Users - Thành công khi tài khoản có quyền ADMIN")
    @WithMockUser(authorities = "ROLE_ADMIN")
    void getAllUsers_WithAdminRole_ShouldReturnPageResponse() throws Exception {
        PageResponse<UserResponse> mockPage = new PageResponse<>(1, 1, 1, 10, List.of(sampleUserResponse));
        when(userService.getAllUsers(anyInt(), anyInt())).thenReturn(mockPage);

        mockMvc.perform(get("/api/users")
                        .param("page", "1")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.result.data[0].username").value("josephhieu"));

        verify(userService, times(1)).getAllUsers(1, 10);
    }

    @Test
    @DisplayName("Get All Users - Bị từ chối (403 Forbidden) khi tài khoản chỉ có quyền USER")
    @WithMockUser(authorities = "ROLE_USER")
    void getAllUsers_WithUserRole_ShouldReturnForbidden() throws Exception {
        mockMvc.perform(get("/api/users")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        verify(userService, never()).getAllUsers(anyInt(), anyInt());
    }

    @Test
    @DisplayName("Get My Profile - Thành công với mọi tài khoản đăng nhập")
    @WithMockUser(authorities = "ROLE_USER")
    void getMyProfile_ShouldReturnUserProfile() throws Exception {
        when(userService.getMyProfile()).thenReturn(sampleUserResponse);

        mockMvc.perform(get("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.result.fullname").value("Nguyen Hoang Hieu"));

        verify(userService, times(1)).getMyProfile();
    }

    @Test
    @DisplayName("Update Profile - Thành công khi truyền dữ liệu hợp lệ")
    @WithMockUser(authorities = "ROLE_USER")
    void updateProfile_WithValidData_ShouldReturnUpdatedUser() throws Exception {
        when(userService.updateProfile(any(UserUpdateRequest.class))).thenReturn(sampleUserResponse);

        mockMvc.perform(put("/api/users/me")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validUpdateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Cập nhật thông tin hồ sơ thành công!"));

        verify(userService, times(1)).updateProfile(any(UserUpdateRequest.class));
    }

    @Test
    @DisplayName("Update Profile - Thất bại (400 Bad Request) do vi phạm Validation đầu vào")
    @WithMockUser(authorities = "ROLE_USER")
    void updateProfile_WithInvalidData_ShouldReturnValidationError() throws Exception {
        // Tạo request lỗi: tên trống, tuổi vượt khung quy định (120)
        UserUpdateRequest invalidRequest = new UserUpdateRequest("", 150);

        mockMvc.perform(put("/api/users/me")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4007)); // Trường dữ liệu bắt buộc / Dữ liệu không hợp lệ

        verify(userService, never()).updateProfile(any());
    }

    @Test
    @DisplayName("Delete User - Thành công khi tài khoản có quyền ADMIN")
    @WithMockUser(authorities = "ROLE_ADMIN")
    void deleteUser_WithAdminRole_ShouldReturnOk() throws Exception {
        UUID idToBeDeleted = UUID.randomUUID();
        doNothing().when(userService).deleteUser(idToBeDeleted);

        mockMvc.perform(delete("/api/users/{id}", idToBeDeleted)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.result").value("OK"))
                .andExpect(jsonPath("$.message").value("Đã xóa thành công người dùng khỏi hệ thống!"));

        verify(userService, times(1)).deleteUser(idToBeDeleted);
    }

    @Test
    @DisplayName("Delete User - Bị chặn (403 Forbidden) khi tài khoản không phải ADMIN")
    @WithMockUser(authorities = "ROLE_USER")
    void deleteUser_WithUserRole_ShouldReturnForbidden() throws Exception {
        UUID idToBeDeleted = UUID.randomUUID();

        mockMvc.perform(delete("/api/users/{id}", idToBeDeleted)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        verify(userService, never()).deleteUser(any());
    }
}