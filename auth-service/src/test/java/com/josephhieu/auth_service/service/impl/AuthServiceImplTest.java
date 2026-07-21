package com.josephhieu.auth_service.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.josephhieu.auth_service.config.SecurityConfig;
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
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock private AuthRepository authRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private SecurityConfig.JwtProvider jwtProvider;
    @Mock private UserSessionRepository userSessionRepository;
    @Mock private OutboxRepository outboxRepository;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;

    @Spy private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks private AuthServiceImpl authService;

    private AuthEntity sampleAuth;
    private RoleEntity sampleRole;

    @BeforeEach
    void setUp() {

        objectMapper.registerModule(new JavaTimeModule());

        ReflectionTestUtils.setField(authService, "accessTokenExpirationMs", 1800000L);
        ReflectionTestUtils.setField(authService, "refreshTokenExpirationMs", 604800000L);

        sampleRole = RoleEntity.builder().id(1L).roleName("ROLE_USER").description("User role").build();

        sampleAuth = AuthEntity.builder()
                .id(UUID.randomUUID())
                .username("josephhieu")
                .password("encoded_password")
                .isActive(true)
                .build();

        UserRoleEntity userRole = UserRoleEntity.builder()
                .id(new UserRoleId(sampleAuth.getId(), sampleRole.getId()))
                .user(sampleAuth)
                .role(sampleRole)
                .build();
        sampleAuth.setUserRoles(Set.of(userRole));
    }

    private void mockRedisOps() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    // ==========================================
    // 1. TEST CHO LUỒNG ĐĂNG KÝ (SIGNUP)
    // ==========================================
    @Nested
    class SignupTest {
        @Test
        void signup_Success() {
            // Arrange
            UserCreationRequest request = new UserCreationRequest("josephhieu", "password123", "Hoang Hieu", 20);
            when(authRepository.existsByUsername(request.username())).thenReturn(false);
            when(passwordEncoder.encode(request.password())).thenReturn("encoded_password");
            when(roleRepository.findByName("ROLE_USER")).thenReturn(Optional.of(sampleRole));

            when(authRepository.save(any(AuthEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);

            // Act
            AuthResponse response = authService.signup(request);

            // Assert
            assertNotNull(response);
            assertEquals("josephhieu", response.username());
            assertEquals("Hoang Hieu", response.fullname());

            verify(authRepository, times(1)).save(any(AuthEntity.class));
            verify(outboxRepository, times(1)).save(outboxCaptor.capture());

            OutboxEvent event = outboxCaptor.getValue();
            assertEquals("AUTH", event.getAggregateType());
            assertEquals("USER_REGISTER", event.getEventType());
            assertEquals(OutboxStatus.PENDING, event.getStatus());
        }

        @Test
        void signup_UsernameExisted_ThrowAppException() {
            // Arrange
            UserCreationRequest request = new UserCreationRequest("josephhieu", "password123", "Hoang Hieu", 20);
            when(authRepository.existsByUsername(request.username())).thenReturn(true);

            // Act & Assert
            AppException exception = assertThrows(AppException.class, () -> authService.signup(request));
            assertEquals(ErrorCode.USER_EXISTED, exception.getErrorCode());
            verify(authRepository, never()).save(any());
        }
    }

    // ==========================================
    // 2. TEST CHO LUỒNG ĐĂNG NHẬP (LOGIN)
    // ==========================================
    @Nested
    class LoginTest {
        @Test
        void login_Success() {
            // Arrange
            LoginRequest request = new LoginRequest("josephhieu", "password123");
            mockRedisOps();

            when(authRepository.findByUsername(request.username())).thenReturn(Optional.of(sampleAuth));
            when(passwordEncoder.matches(request.password(), sampleAuth.getPassword())).thenReturn(true);
            when(jwtProvider.generateAccessToken(any(), any())).thenReturn("mocked_access_token");
            when(authRepository.save(any(AuthEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            LoginResponse response = authService.login(request);

            // Assert
            assertNotNull(response);
            assertEquals("mocked_access_token", response.accessToken());
            assertNotNull(response.refreshToken());
            assertTrue(response.roles().contains("ROLE_USER"));

            verify(userSessionRepository, times(1)).deleteByAuthEntityId(sampleAuth.getId());
            verify(userSessionRepository, times(1)).save(any(UserSessionEntity.class));
            verify(valueOperations, times(1)).set(eq("active-session:" + sampleAuth.getId()), anyString());
        }

        @Test
        void login_WrongPassword_ThrowAppException() {
            // Arrange
            LoginRequest request = new LoginRequest("josephhieu", "wrong_pass");
            when(authRepository.findByUsername(request.username())).thenReturn(Optional.of(sampleAuth));
            when(passwordEncoder.matches(request.password(), sampleAuth.getPassword())).thenReturn(false);

            // Act & Assert
            AppException exception = assertThrows(AppException.class, () -> authService.login(request));
            assertEquals(ErrorCode.UNAUTHENTICATED, exception.getErrorCode());
        }

        @Test
        void login_AccountDisabled_ThrowAppException() {
            // Arrange
            LoginRequest request = new LoginRequest("josephhieu", "password123");
            sampleAuth.setIsActive(false); // Khóa tài khoản
            when(authRepository.findByUsername(request.username())).thenReturn(Optional.of(sampleAuth));

            // Act & Assert
            AppException exception = assertThrows(AppException.class, () -> authService.login(request));
            assertEquals(ErrorCode.ACCOUNT_DISABLED, exception.getErrorCode());
        }
    }

    // ==========================================
    // 3. TEST CHO LUỒNG REFRESH TOKEN
    // ==========================================
    @Nested
    class RefreshTokenTest {
        @Test
        void refresh_Success() {
            // Arrange
            RefreshRequest request = new RefreshRequest("valid_refresh_token");
            mockRedisOps();

            UserSessionEntity session = UserSessionEntity.builder()
                    .authEntity(sampleAuth)
                    .refreshToken("valid_refresh_token")
                    .isValid(true)
                    .expiresAt(LocalDateTime.now().plusDays(1))
                    .build();

            when(userSessionRepository.findByRefreshToken(request.refreshToken())).thenReturn(Optional.of(session));
            when(jwtProvider.generateAccessToken(any(), any())).thenReturn("new_access_token");
            when(authRepository.save(any(AuthEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            LoginResponse response = authService.refresh(request);

            // Assert
            assertNotNull(response);
            assertEquals("new_access_token", response.accessToken());
            assertFalse(session.getIsValid());

            verify(userSessionRepository, times(1)).save(session);
            verify(userSessionRepository, times(1)).save(argThat(s -> s != session));
        }

        @Test
        void refresh_DetectReuse_RevokeAllSessions() {
            // Arrange
            RefreshRequest request = new RefreshRequest("reused_refresh_token");
            UserSessionEntity compromisedSession = UserSessionEntity.builder()
                    .authEntity(sampleAuth)
                    .refreshToken("reused_refresh_token")
                    .isValid(false)
                    .expiresAt(LocalDateTime.now().plusDays(1))
                    .build();

            when(userSessionRepository.findByRefreshToken(request.refreshToken())).thenReturn(Optional.of(compromisedSession));

            // Act & Assert
            AppException exception = assertThrows(AppException.class, () -> authService.refresh(request));
            assertEquals(ErrorCode.TOKEN_INVALID, exception.getErrorCode());

            verify(userSessionRepository, times(1)).deleteByAuthEntityId(sampleAuth.getId());
            verify(userSessionRepository, never()).save(any(UserSessionEntity.class));
        }

        @Test
        void refresh_TokenExpired_ThrowAppException() {
            // Arrange
            RefreshRequest request = new RefreshRequest("expired_refresh_token");
            UserSessionEntity expiredSession = UserSessionEntity.builder()
                    .authEntity(sampleAuth)
                    .refreshToken("expired_refresh_token")
                    .isValid(true)
                    .expiresAt(LocalDateTime.now().minusDays(1))
                    .build();

            when(userSessionRepository.findByRefreshToken(request.refreshToken())).thenReturn(Optional.of(expiredSession));

            // Act & Assert
            AppException exception = assertThrows(AppException.class, () -> authService.refresh(request));
            assertEquals(ErrorCode.REFRESH_TOKEN_EXPIRED, exception.getErrorCode());
            verify(userSessionRepository, times(1)).delete(expiredSession);
        }
    }

    // ==========================================
    // 4. TEST CHO LUỒNG ĐĂNG XUẤT (LOGOUT)
    // ==========================================
    @Nested
    class LogoutTest {
        @Test
        void logout_Success() {
            // Arrange
            LogoutRequest request = new LogoutRequest("mock_access_token", "mock_refresh_token");
            mockRedisOps();

            Claims claims = mock(Claims.class);
            when(claims.getId()).thenReturn("jti-123");

            Date futureExpiration = new Date(System.currentTimeMillis() + 60000);
            when(claims.getExpiration()).thenReturn(futureExpiration);

            when(jwtProvider.validateToken(request.accessToken())).thenReturn(claims);

            UserSessionEntity activeSession = UserSessionEntity.builder()
                    .authEntity(sampleAuth)
                    .refreshToken("mock_refresh_token")
                    .build();
            when(userSessionRepository.findByRefreshToken(request.refreshToken())).thenReturn(Optional.of(activeSession));
            when(authRepository.save(any(AuthEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // Act
            assertDoesNotThrow(() -> authService.logout(request));

            // Assert
            assertNull(sampleAuth.getCurrentJti());
            verify(authRepository, times(1)).save(sampleAuth);
            verify(userSessionRepository, times(1)).delete(activeSession);
            verify(valueOperations, times(1)).set(eq("blacklist:jti-123"), eq("true"), any(java.time.Duration.class));
        }
    }
}