package com.josephhieu.auth_service.controller;

import com.josephhieu.auth_service.common.dto.response.ApiResponse;
import com.josephhieu.auth_service.dto.request.LoginRequest;
import com.josephhieu.auth_service.dto.request.LogoutRequest;
import com.josephhieu.auth_service.dto.request.RefreshRequest;
import com.josephhieu.auth_service.dto.request.UserCreationRequest;
import com.josephhieu.auth_service.dto.response.AuthResponse;
import com.josephhieu.auth_service.dto.response.LoginResponse;
import com.josephhieu.auth_service.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthController {

    AuthService authService;

    @PostMapping("/signup")
    public ApiResponse<AuthResponse> signup(@Valid @RequestBody UserCreationRequest request,
                                            HttpServletRequest httpServletRequest) {

        log.info("Nhận Request đăng ký hệ thống cho username: {}", request.username());
        AuthResponse authResponse = authService.signup(request);

        return ApiResponse.success(
                authResponse,
                "Đăng ký tài khoản thành công!",
                httpServletRequest.getRequestURI()
        );
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request,
                                            HttpServletRequest httpServletRequest) {
        log.info("Nhận Request đăng nhập cho username: {}", request.username());

        LoginResponse loginResponse = authService.login(request);

        return ApiResponse.success(
                loginResponse,
                "Đăng nhập thành công!",
                httpServletRequest.getRequestURI()
        );
    }

    @PostMapping("/refresh")
    public ApiResponse<LoginResponse> refresh(@Valid @RequestBody RefreshRequest request, HttpServletRequest httpServletRequest) {
        log.info("Nhận Request làm mới Access Token từ Refresh Token.");

        LoginResponse loginResponse = authService.refresh(request);

        return ApiResponse.success(
                loginResponse,
                "Làm mới Token thành công!",
                httpServletRequest.getRequestURI()
        );
    }

    @PostMapping("/logout")
    public ApiResponse<String> logout(@Valid @RequestBody LogoutRequest request, HttpServletRequest httpServletRequest) {

        authService.logout(request);
        return ApiResponse.success(
                "OK",
                "Đăng xuất tài khoản thành công",
                httpServletRequest.getRequestURI()
        );
    }
}
