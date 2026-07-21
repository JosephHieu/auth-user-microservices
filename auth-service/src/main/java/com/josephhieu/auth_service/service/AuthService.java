package com.josephhieu.auth_service.service;

import com.josephhieu.auth_service.dto.request.LoginRequest;
import com.josephhieu.auth_service.dto.request.LogoutRequest;
import com.josephhieu.auth_service.dto.request.RefreshRequest;
import com.josephhieu.auth_service.dto.request.UserCreationRequest;
import com.josephhieu.auth_service.dto.response.AuthResponse;
import com.josephhieu.auth_service.dto.response.LoginResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);

    LoginResponse refresh(RefreshRequest request);

    AuthResponse signup(UserCreationRequest request);

    void logout(LogoutRequest request);
}
