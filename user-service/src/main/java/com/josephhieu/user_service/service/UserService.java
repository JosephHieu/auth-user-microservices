package com.josephhieu.user_service.service;

import com.josephhieu.user_service.common.dto.response.PageResponse;
import com.josephhieu.user_service.dto.request.UserUpdateRequest;
import com.josephhieu.user_service.dto.response.UserResponse;

import java.util.UUID;

public interface UserService {

    UserResponse updateProfile(UserUpdateRequest request);

    UserResponse getMyProfile();

    void deleteUser(UUID userId);

    PageResponse<UserResponse> getAllUsers(int page, int size);
}
