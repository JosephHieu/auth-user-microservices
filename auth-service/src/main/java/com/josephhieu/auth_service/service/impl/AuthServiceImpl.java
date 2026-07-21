package com.josephhieu.auth_service.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.auth_service.config.SecurityConfig;
import com.josephhieu.auth_service.dto.event.UserRegisterEvent;
import com.josephhieu.auth_service.dto.request.LoginRequest;
import com.josephhieu.auth_service.dto.request.LogoutRequest;
import com.josephhieu.auth_service.dto.request.RefreshRequest;
import com.josephhieu.auth_service.dto.request.UserCreationRequest;
import com.josephhieu.auth_service.dto.response.AuthResponse;
import com.josephhieu.auth_service.dto.response.LoginResponse;
import com.josephhieu.auth_service.entity.*;
import com.josephhieu.auth_service.enums.OutboxStatus;
import com.josephhieu.auth_service.exception.AppException;
import com.josephhieu.auth_service.exception.ErrorCode;
import com.josephhieu.auth_service.repository.AuthRepository;
import com.josephhieu.auth_service.repository.OutboxRepository;
import com.josephhieu.auth_service.repository.RoleRepository;
import com.josephhieu.auth_service.repository.UserSessionRepository;
import com.josephhieu.auth_service.service.AuthService;
import io.jsonwebtoken.Claims;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthServiceImpl implements AuthService {

    AuthRepository authRepository;
    RoleRepository roleRepository;
    PasswordEncoder passwordEncoder;
    SecurityConfig.JwtProvider jwtProvider;
    UserSessionRepository userSessionRepository;

    OutboxRepository outboxRepository;
    ObjectMapper objectMapper;

    StringRedisTemplate redisTemplate;
    RabbitTemplate rabbitTemplate;

    @Value("${jwt.refresh-token-expiration}")
    @NonFinal
    long refreshTokenExpirationMs;

    @Value("${jwt.access-token-expiration}")
    @NonFinal
    long accessTokenExpirationMs;

    @Override
    @Transactional
    public AuthResponse signup(UserCreationRequest request) {

        if (authRepository.existsByUsername(request.username())) {
            log.warn("Đăng ký thất bại: Username '{}' đã tồn tại trong Auth DB", request.username());
            throw new AppException(ErrorCode.USER_EXISTED);
        }

        LocalDateTime now = LocalDateTime.now();
        UUID newUserId = UUID.randomUUID();

        AuthEntity authEntity = AuthEntity.builder()
                .id(newUserId)
                .username(request.username())
                .password(passwordEncoder.encode(request.password()))
                .isActive(true)
                .build();

        RoleEntity defaultRole = roleRepository.findByName("ROLE_USER")
                .orElseThrow(() -> new RuntimeException("Lỗi hệ thống: Quyền ROLE_USER chưa được khởi tạo dưới DB!"));

        UserRoleId userRoleId = new UserRoleId(newUserId, defaultRole.getId());

        UserRoleEntity userRoleEntity = UserRoleEntity.builder()
                .id(userRoleId)
                .user(authEntity)
                .role(defaultRole)
                .build();

        authEntity.setUserRoles(Set.of(userRoleEntity));

        authRepository.save(authEntity);
        log.info("Đã lưu danh tính thành công và tự động cấp quyền ROLE_USER cho ID: {}", newUserId);

        UserRegisterEvent registerEvent = new UserRegisterEvent(
                newUserId,
                request.username(),
                request.fullname(),
                request.age(),
                now
        );

        String payload;
        try {
            payload = objectMapper.writeValueAsString(registerEvent);
        } catch (JsonProcessingException e) {
            log.error("Cannot serialize registerEvent", e);
            throw new RuntimeException("Outbox serialization failed", e);
        }

        try {
            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .id(UUID.randomUUID())
                    .aggregateType("AUTH")
                    .eventType("USER_REGISTER")
                    .payload(payload)
                    .status(OutboxStatus.PENDING)
                    .retryCount(0)
                    .createdAt(now)
                    .build();

            outboxRepository.save(outboxEvent);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        return new AuthResponse(
                newUserId,
                authEntity.getUsername(),
                request.fullname(),
                request.age(),
                now
        );
    }

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        log.info("Đang xử lý đăng nhập cho tài khoản: {}", request.username());

        AuthEntity authEntity = authRepository.findByUsername(request.username())
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));

        if (!authEntity.getIsActive()) {

            throw new AppException(
                    ErrorCode.ACCOUNT_DISABLED
            );
        }

        if (!passwordEncoder.matches(request.password(), authEntity.getPassword())) {
            log.warn("Đăng nhập thất bại: Sai mật khẩu cho tài khoản '{}'", request.username());
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        userSessionRepository.deleteByAuthEntityId(authEntity.getId());
        log.info("Đã dọn dẹp các phiên làm việc cũ của user: {}", authEntity.getUsername());

        String newJti = UUID.randomUUID().toString();
        authEntity.setCurrentJti(newJti);
        authRepository.save(authEntity);

        redisTemplate.opsForValue().set(
                "active-session:" + authEntity.getId(),
                newJti
        );

        String accessToken = jwtProvider.generateAccessToken(authEntity, newJti);
        String refreshToken = UUID.randomUUID().toString();

        List<String> roles = authEntity.getUserRoles() != null ?
                authEntity.getUserRoles().stream()
                        .map(UserRoleEntity::getRole)
                        .map(RoleEntity::getRoleName)
                        .toList() :
                Collections.emptyList();

        LocalDateTime expiresAt = LocalDateTime.now().plus(java.time.Duration.ofMillis(refreshTokenExpirationMs));
        UserSessionEntity userSession = UserSessionEntity.builder()
                .authEntity(authEntity)
                .refreshToken(refreshToken)
                .expiresAt(expiresAt)
                .isValid(true)
                .build();

        userSessionRepository.save(userSession);
        log.info("Đăng nhập THÀNH CÔNG! Đã cấp phát cặp Token mới kèm theo quyền: {}", roles);

        return new LoginResponse(
                accessToken,
                refreshToken,
                "Bearer",
                accessTokenExpirationMs,
                roles);
    }

    @Override
    @Transactional
    public LoginResponse refresh(RefreshRequest request) {
        log.info("Đang xử lý yêu cầu làm mới Access Token...");

        UserSessionEntity session = userSessionRepository.findByRefreshToken(request.refreshToken())
                .orElseThrow(() -> new AppException(ErrorCode.REFRESH_TOKEN_NOT_FOUND));

        if (!session.getIsValid()) {
            log.warn("CẢNH BÁO BẢO MẬT: Phát hiện hành vi sử dụng lại Refresh Token cũ của User ID: {}! Tiến hành hủy toàn bộ các phiên hoạt động.", session.getAuthEntity().getId());
            userSessionRepository.deleteByAuthEntityId(session.getAuthEntity().getId());
            throw new AppException(ErrorCode.TOKEN_INVALID);
        }

        if (session.getExpiresAt().isBefore(LocalDateTime.now())) {
            log.warn("Refresh Token đã hết hạn sử dụng vào lúc: {}", session.getExpiresAt());
            userSessionRepository.delete(session);
            throw new AppException(ErrorCode.REFRESH_TOKEN_EXPIRED);
        }

        session.setIsValid(false);
        userSessionRepository.save(session);

        AuthEntity authEntity = session.getAuthEntity();
        String newJti = UUID.randomUUID().toString();
        authEntity.setCurrentJti(newJti);
        authRepository.save(authEntity);

        redisTemplate.opsForValue().set(
                "active-session:" + authEntity.getId(),
                newJti
        );

        String newAccessToken = jwtProvider.generateAccessToken(authEntity, newJti);
        String newRefreshToken = UUID.randomUUID().toString();
        LocalDateTime expiresAt = LocalDateTime.now().plus(java.time.Duration.ofMillis(refreshTokenExpirationMs));

        UserSessionEntity newSession = UserSessionEntity.builder()
                .authEntity(authEntity)
                .refreshToken(newRefreshToken)
                .expiresAt(expiresAt)
                .isValid(true)
                .build();

        userSessionRepository.save(newSession);

        log.info("Đổi token thành công! Đã áp dụng cơ chế Token Rotation bảo mật.");

        List<String> roles = authEntity.getUserRoles() != null ?
                authEntity.getUserRoles().stream()
                        .map(UserRoleEntity::getRole)
                        .map(RoleEntity::getRoleName)
                        .toList() :
                Collections.emptyList();

        return new LoginResponse(
                newAccessToken,
                newRefreshToken,
                "Bearer",
                accessTokenExpirationMs,
                roles);
    }

    @Override
    @Transactional
    public void logout(LogoutRequest request) {
        log.info("Nhận yêu cầu đăng xuất hệ thống dựa trên Refresh Token.");

        Claims claims = jwtProvider.validateToken(request.accessToken());

        String jti = claims.getId();

        long ttl = claims.getExpiration().getTime() - System.currentTimeMillis();

        redisTemplate.opsForValue().set(
                "blacklist:" + jti,
                "true",
                Duration.ofMillis(ttl)
        );

        UserSessionEntity session = userSessionRepository.findByRefreshToken(request.refreshToken())
                .orElseThrow(() -> new AppException(ErrorCode.REFRESH_TOKEN_NOT_FOUND));

        AuthEntity authEntity = session.getAuthEntity();

        authEntity.setCurrentJti(null);

        authRepository.save(authEntity);
        userSessionRepository.delete(session);
        log.info("[SUCCESS] Đã xóa phiên làm việc thành công. Người dùng đã đăng xuất!");
    }
}