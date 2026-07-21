package com.josephhieu.user_service.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.user_service.common.dto.response.PageResponse;
import com.josephhieu.user_service.dto.request.UserUpdateRequest;
import com.josephhieu.user_service.dto.response.UserResponse;
import com.josephhieu.user_service.entity.OutboxEvent;
import com.josephhieu.user_service.entity.UserEntity;
import com.josephhieu.user_service.enums.OutboxStatus;
import com.josephhieu.user_service.exception.AppException;
import com.josephhieu.user_service.exception.ErrorCode;
import com.josephhieu.user_service.repository.OutboxRepository;
import com.josephhieu.user_service.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private OutboxRepository outboxRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private UserServiceImpl userService;

    private UUID userId;
    private UserEntity sampleUser;

    @BeforeEach
    void initData() {
        userId = UUID.randomUUID();
        sampleUser = UserEntity.builder()
                .id(userId)
                .username("josephhieu")
                .fullname("Hieu Joseph")
                .age(22)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    private void mockSecurityContext(UUID mockId) {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn(mockId.toString());

        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);

        SecurityContextHolder.setContext(securityContext);
    }

    // ==========================================
    // 1. TEST CHO HÀM getAllUsers
    // ==========================================
    @Nested
    class GetAllUsersTest {
        @Test
        void getAllUsers_Success() {
            int page = 1;
            int size = 10;
            Pageable pageable = PageRequest.of(0, size, Sort.by("createdAt").descending());
            Page<UserEntity> userPage = new PageImpl<>(List.of(sampleUser), pageable, 1);

            when(userRepository.findAll(pageable)).thenReturn(userPage);

            PageResponse<UserResponse> result = userService.getAllUsers(page, size);

            assertNotNull(result);
            assertEquals(1, result.currentPage());
            assertEquals(1, result.data().size());
            assertEquals("josephhieu", result.data().getFirst().username());
            verify(userRepository, times(1)).findAll(pageable);
        }
    }

    // ==========================================
    // 2. TEST CHO HÀM getMyProfile
    // ==========================================
    @Nested
    class GetMyProfileTest {
        @Test
        void getMyProfile_Success() {
            mockSecurityContext(userId);
            when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));

            UserResponse response = userService.getMyProfile();

            assertNotNull(response);
            assertEquals(userId, response.id());
            assertEquals("josephhieu", response.username());
        }

        @Test
        void getMyProfile_UserNotFound_ThrowAppException() {
            mockSecurityContext(userId);
            when(userRepository.findById(userId)).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class, () -> userService.getMyProfile());
            assertEquals(ErrorCode.USER_NOT_EXISTED, exception.getErrorCode());
        }
    }

    // ==========================================
    // 3. TEST CHO HÀM updateProfile
    // ==========================================
    @Nested
    class UpdateProfileTest {
        @Test
        void updateProfile_Success() {
            mockSecurityContext(userId);
            UserUpdateRequest request = new UserUpdateRequest("Hieu New Name", 25);

            when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));
            when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            UserResponse response = userService.updateProfile(request);

            assertNotNull(response);
            assertEquals("Hieu New Name", response.fullname());
            assertEquals(25, response.age());
            verify(userRepository, times(1)).save(any(UserEntity.class));
        }

        @Test
        void updateProfile_UserNotFound_ThrowAppException() {
            mockSecurityContext(userId);
            UserUpdateRequest request = new UserUpdateRequest("Name", 20);
            when(userRepository.findById(userId)).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class, () -> userService.updateProfile(request));
            assertEquals(ErrorCode.USER_NOT_EXISTED, exception.getErrorCode());
            verify(userRepository, never()).save(any(UserEntity.class));
        }
    }

    // ==========================================
    // 4. TEST CHO HÀM deleteUser
    // ==========================================
    @Nested
    class DeleteUserTest {
        @Test
        void deleteUser_Success() throws JsonProcessingException {
            when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));
            doNothing().when(userRepository).deleteById(userId);

            ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);

            userService.deleteUser(userId);

            verify(userRepository, times(1)).deleteById(userId);
            verify(outboxRepository, times(1)).save(outboxCaptor.capture());

            OutboxEvent savedOutbox = outboxCaptor.getValue();
            assertNotNull(savedOutbox);
            assertEquals("USER", savedOutbox.getAggregateType());
            assertEquals("USER_DELETE", savedOutbox.getEventType());
            assertEquals(OutboxStatus.PENDING, savedOutbox.getStatus());
            assertEquals(0, savedOutbox.getRetryCount());

            String payload = savedOutbox.getPayload();
            assertTrue(payload.contains(userId.toString()));
            assertTrue(payload.contains("josephhieu"));
        }

        @Test
        void deleteUser_UserNotFound_ThrowAppException() {
            when(userRepository.findById(userId)).thenReturn(Optional.empty());

            AppException exception = assertThrows(AppException.class, () -> userService.deleteUser(userId));
            assertEquals(ErrorCode.USER_NOT_EXISTED, exception.getErrorCode());

            verify(userRepository, never()).deleteById(any());
            verify(outboxRepository, never()).save(any());
        }

        @Test
        void deleteUser_JsonException_ThrowRuntimeException() throws JsonProcessingException {

            when(userRepository.findById(userId)).thenReturn(Optional.of(sampleUser));

            when(objectMapper.writeValueAsString(any())).thenThrow(new JsonProcessingException("Mock JSON Error") {});

            assertThrows(RuntimeException.class, () -> userService.deleteUser(userId));

            verify(userRepository, times(1)).deleteById(userId);
            verify(outboxRepository, never()).save(any());
        }
    }
}