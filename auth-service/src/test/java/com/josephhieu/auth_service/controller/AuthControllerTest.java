package com.josephhieu.auth_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.auth_service.config.SecurityConfig;
import com.josephhieu.auth_service.dto.request.LoginRequest;
import com.josephhieu.auth_service.dto.request.LogoutRequest;
import com.josephhieu.auth_service.dto.request.RefreshRequest;
import com.josephhieu.auth_service.dto.request.UserCreationRequest;
import com.josephhieu.auth_service.dto.response.AuthResponse;
import com.josephhieu.auth_service.dto.response.LoginResponse;
import com.josephhieu.auth_service.repository.AuthRepository;
import com.josephhieu.auth_service.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;

    // ==========================================
    // MOCK CÁC BEAN HẠ TẦNG ĐỂ TRÁNH LỖI SẬP CONTEXT
    // ==========================================
    @MockitoBean
    private SecurityConfig.JwtProvider jwtProvider; // Giải cứu UnsatisfiedDependencyException cho JwtAuthenticationFilter

    @MockitoBean
    private AuthRepository authRepository; // Giải cứu dependency nằm trong JwtAuthenticationFilter

    private UserCreationRequest validSignupRequest;
    private LoginRequest validLoginRequest;

    @BeforeEach
    void setUp() {
        validSignupRequest = new UserCreationRequest("josephhieu", "password123", "Nguyen Hoang Hieu", 22);
        validLoginRequest = new LoginRequest("josephhieu", "password123");
    }

    @Test
    @DisplayName("Signup - Thành công -> Trả về ApiResponse code 1000")
    @WithMockUser
    void signup_WithValidRequest_ShouldReturnSuccess() throws Exception {
        AuthResponse mockResponse = new AuthResponse(UUID.randomUUID(), "josephhieu", "Nguyen Hoang Hieu", 22, LocalDateTime.now());
        when(authService.signup(any(UserCreationRequest.class))).thenReturn(mockResponse);

        mockMvc.perform(post("/api/auth/signup")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validSignupRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng ký tài khoản thành công!"))
                .andExpect(jsonPath("$.result.username").value("josephhieu"));

        verify(authService, times(1)).signup(any(UserCreationRequest.class));
    }

    @Test
    @DisplayName("Signup - Thất bại do vi phạm validate đầu vào (Dữ liệu trống/Không đủ ký tự)")
    @WithMockUser
    void signup_WithInvalidRequest_ShouldReturnValidationError() throws Exception {
        UserCreationRequest invalidRequest = new UserCreationRequest("hiu", "123", "", 17);

        mockMvc.perform(post("/api/auth/signup")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(4007));

        verify(authService, never()).signup(any());
    }

    @Test
    @DisplayName("Login - Thành công -> Cấp cặp Token mới")
    @WithMockUser
    void login_WithValidRequest_ShouldReturnTokens() throws Exception {
        LoginResponse mockLoginResponse = new LoginResponse("access-token", "refresh-token", "Bearer", 1800000, List.of("ROLE_USER"));
        when(authService.login(any(LoginRequest.class))).thenReturn(mockLoginResponse);

        mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLoginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("Đăng nhập thành công!"))
                .andExpect(jsonPath("$.result.accessToken").value("access-token"));
    }

    @Test
    @DisplayName("Refresh Token - Thành công -> Trả về bộ Token rotated")
    @WithMockUser
    void refresh_WithValidRequest_ShouldReturnNewTokens() throws Exception {
        RefreshRequest refreshRequest = new RefreshRequest("old-refresh-token");
        LoginResponse mockLoginResponse = new LoginResponse("new-access-token", "new-refresh-token", "Bearer", 1800000, List.of("ROLE_USER"));

        when(authService.refresh(any(RefreshRequest.class))).thenReturn(mockLoginResponse);

        mockMvc.perform(post("/api/auth/refresh")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(refreshRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.result.refreshToken").value("new-refresh-token"));
    }

    @Test
    @DisplayName("Logout - Thành công -> Thu hồi Token")
    @WithMockUser
    void logout_WithValidRequest_ShouldReturnOk() throws Exception {
        doNothing().when(authService).logout(any(LogoutRequest.class));

        LogoutRequest logoutRequest = new LogoutRequest("access-token", "refresh-token");

        mockMvc.perform(post("/api/auth/logout")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(logoutRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.result").value("OK"))
                .andExpect(jsonPath("$.message").value("Đăng xuất tài khoản thành công"));

        verify(authService, times(1)).logout(any(LogoutRequest.class));
    }
}