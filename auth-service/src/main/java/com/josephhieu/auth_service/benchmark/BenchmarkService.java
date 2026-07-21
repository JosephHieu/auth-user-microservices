package com.josephhieu.auth_service.benchmark;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.josephhieu.auth_service.dto.event.UserRegisterEvent;
import com.josephhieu.auth_service.entity.AuthEntity;
import com.josephhieu.auth_service.entity.OutboxEvent;
import com.josephhieu.auth_service.enums.OutboxStatus;
import com.josephhieu.auth_service.repository.AuthRepository;
import com.josephhieu.auth_service.repository.OutboxRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class BenchmarkService {

    private final AuthRepository authRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final PasswordEncoder passwordEncoder;

    public void generateUsers(int total) {

        long currentUsers = authRepository.count();

        int startIndex = (int) currentUsers + 1;

        int batchSize = 10000;

        String encodedPassword =
                passwordEncoder.encode("12345678");

        for (
                int start = startIndex;
                start < startIndex + total;
                start += batchSize
        ) {

            int end =
                    Math.min(
                            start + batchSize - 1,
                            startIndex + total - 1
                    );

            generateBatch(
                    start,
                    end,
                    encodedPassword
            );
        }
    }

    @Transactional
    public void generateBatch(
            int start,
            int end,
            String encodedPassword
    ) {

        List<AuthEntity> credentials =
                new ArrayList<>(end - start + 1);

        List<OutboxEvent> events =
                new ArrayList<>(end - start + 1);
        for (int i = start; i <= end; i++) {

            UUID userId = UUID.randomUUID();

            credentials.add(
                    AuthEntity.builder()
                            .id(userId)
                            .username("bench_user_" + i)
                            .password(encodedPassword)
                            .isActive(true)
                            .build()
            );
            UserRegisterEvent event =
                    new UserRegisterEvent(
                            userId,
                            "bench_user_" + i,
                            "Fullname " + i,
                            20,
                            LocalDateTime.now()
                    );

            try {

                events.add(
                        OutboxEvent.builder()
                                .id(UUID.randomUUID())
                                .aggregateType("USER")
                                .eventType("USER_REGISTER")
                                .payload(
                                        objectMapper.writeValueAsString(event)
                                )
                                .status(OutboxStatus.PENDING)
                                .retryCount(0)
                                .createdAt(LocalDateTime.now())
                                .build()
                );

            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        authRepository.saveAll(credentials);
        outboxRepository.saveAll(events);

        log.info(
                "Generated users {} -> {}",
                start,
                end
        );
    }
}
