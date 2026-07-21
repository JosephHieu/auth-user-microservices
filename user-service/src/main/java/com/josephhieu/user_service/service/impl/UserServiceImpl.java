package com.josephhieu.user_service.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.user_service.common.dto.response.PageResponse;
import com.josephhieu.user_service.dto.event.UserDeleteEvent;
import com.josephhieu.user_service.dto.request.UserUpdateRequest;
import com.josephhieu.user_service.dto.response.UserResponse;
import com.josephhieu.user_service.entity.OutboxEvent;
import com.josephhieu.user_service.entity.UserEntity;
import com.josephhieu.user_service.enums.OutboxStatus;
import com.josephhieu.user_service.exception.AppException;
import com.josephhieu.user_service.exception.ErrorCode;
import com.josephhieu.user_service.repository.OutboxRepository;
import com.josephhieu.user_service.repository.UserRepository;
import com.josephhieu.user_service.service.UserService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserServiceImpl implements UserService {

    UserRepository userRepository;
    RabbitTemplate rabbitTemplate;
    OutboxRepository outboxRepository;
    ObjectMapper objectMapper;

    @Override
    public PageResponse<UserResponse> getAllUsers(int page, int size) {
        log.info("Thực hiện lấy danh sách người dùng phân trang. Trang: {}, Size: {}", page, size);

        Pageable pageable = PageRequest.of(page - 1, size, Sort.by("createdAt").descending());
        Page<UserEntity> userPage = userRepository.findAll(pageable);

        List<UserResponse> data = userPage.getContent().stream()
                .map(this::mapToUserResponse)
                .toList();

        return new PageResponse<>(
                page,
                userPage.getTotalPages(),
                userPage.getTotalElements(),
                userPage.getSize(),
                data
        );
    }

    @Override
    public UserResponse getMyProfile() {
        String currentUserIdStr = SecurityContextHolder.getContext().getAuthentication().getName();
        log.info("Thực hiện bốc profile cho username đang đăng nhập: {}", currentUserIdStr);

        UUID currentUserId = UUID.fromString(currentUserIdStr);
        UserEntity userEntity = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        return mapToUserResponse(userEntity);
    }

    @Override
    @Transactional
    public UserResponse updateProfile(UserUpdateRequest request) {
        String currentUserIdStr = SecurityContextHolder.getContext().getAuthentication().getName();
        log.info("Thực hiện cập nhật hồ sơ cho username: {}", currentUserIdStr);

        UUID currentUserId = UUID.fromString(currentUserIdStr);
        UserEntity userEntity = userRepository.findById(currentUserId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        userEntity.setFullname(request.fullname());
        userEntity.setAge(request.age());
        userEntity.setUpdatedAt(LocalDateTime.now());

        UserEntity updatedUser = userRepository.save(userEntity);
        return mapToUserResponse(updatedUser);
    }

    @Override
    @Transactional
    public void deleteUser(UUID userId) {

        log.info("Thực hiện yêu cầu xóa User ID: {}", userId);

        UserEntity userEntity = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        String usernameToBeDeleted = userEntity.getUsername();

        userRepository.deleteById(userId);
        log.info("Đã xóa vĩnh viễn Profile của User ID: {} (Username: {}) khỏi User DB", userId, usernameToBeDeleted);


        UserDeleteEvent deleteEvent = new UserDeleteEvent(userId, usernameToBeDeleted);
        try {
            OutboxEvent outboxEvent =
                    OutboxEvent.builder()
                            .id(UUID.randomUUID())
                            .aggregateType("USER")
                            .eventType("USER_DELETE")
                            .payload(objectMapper.writeValueAsString(deleteEvent))
                            .status(OutboxStatus.PENDING)
                            .retryCount(0)
                            .createdAt(LocalDateTime.now())
                            .build();

            outboxRepository.save(outboxEvent);

        } catch (Exception e) {

            throw new RuntimeException(e);
        }
    }

    private UserResponse mapToUserResponse(UserEntity user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFullname(),
                user.getAge(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}