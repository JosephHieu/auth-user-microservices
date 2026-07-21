package com.josephhieu.user_service.controller;

import com.josephhieu.user_service.common.dto.response.ApiResponse;
import com.josephhieu.user_service.common.dto.response.PageResponse;
import com.josephhieu.user_service.dto.request.UserUpdateRequest;
import com.josephhieu.user_service.dto.response.UserResponse;
import com.josephhieu.user_service.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserController {

    UserService userService;

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<PageResponse<UserResponse>> getAllUsers(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            HttpServletRequest httpServletRequest) {

        log.info("Nhận request lấy danh sách user phân trang - Page: {}, Size: {}", page, size);
        PageResponse<UserResponse> pageResponse = userService.getAllUsers(page, size);
        return ApiResponse.success(
                pageResponse,
                "Lấy danh sách người dùng phân trang thành công!",
                httpServletRequest.getRequestURI()
        );
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> getMyProfile(HttpServletRequest httpServletRequest) {
        log.info("Nhận request lấy thông tin hồ sơ cá nhân đang đăng nhập.");
        UserResponse userResponse = userService.getMyProfile();
        return ApiResponse.success(
                userResponse,
                "Lấy thông tin cá nhân thành công!",
                httpServletRequest.getRequestURI()
        );
    }

    @PutMapping("/me")
    public ApiResponse<UserResponse> updateProfile(@RequestBody @Valid UserUpdateRequest request,
                                                   HttpServletRequest httpServletRequest) {
        log.info("Nhận request cập nhật hồ sơ cá nhân.");
        UserResponse userResponse = userService.updateProfile(request);
        return ApiResponse.success(
                userResponse,
                "Cập nhật thông tin hồ sơ thành công!",
                httpServletRequest.getRequestURI()
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<String> deleteUser(@PathVariable("id")UUID id,
                                          HttpServletRequest httpServletRequest) {

        log.info("Nhận request xóa vĩnh viễn người dùng có ID: {}", id);
        userService.deleteUser(id);
        return ApiResponse.success(
                "OK",
                "Đã xóa thành công người dùng khỏi hệ thống!",
                httpServletRequest.getRequestURI()
        );
    }
}
