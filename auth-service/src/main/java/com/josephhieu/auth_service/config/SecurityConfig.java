package com.josephhieu.auth_service.config;

import com.josephhieu.auth_service.entity.AuthEntity;
import com.josephhieu.auth_service.entity.RoleEntity;
import com.josephhieu.auth_service.entity.UserRoleEntity;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.session.DisableEncodeUrlFilter;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Date;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final TraceIdFilter traceIdFilter;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/login",
                                "/api/auth/signup",
                                "/api/auth/refresh",
                                "/internal/**"
                        ).permitAll()
                        .anyRequest().authenticated()
                )

                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .addFilterBefore(traceIdFilter, DisableEncodeUrlFilter.class)

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Component
    @Slf4j
    @RequiredArgsConstructor
    public static class JwtProvider {

        @Value("${jwt.secret}")
        private String jwtSecret;

        @Value("${jwt.access-token-expiration}")
        private long accessTokenExpirationMs;

        private SecretKey targetKey;

        @PostConstruct
        public void init() {
            byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
            this.targetKey = Keys.hmacShaKeyFor(keyBytes);
        }

        public String generateAccessToken(AuthEntity authEntity, String jti) {
            Date now = new Date();
            Date expiryDate = new Date(now.getTime() + accessTokenExpirationMs);

            log.info("Đang khởi tạo Access Token cho tài khoản: {}, JTI: {}", authEntity.getUsername(), jti);

            List<String> roles = authEntity.getUserRoles() != null ?
                    authEntity.getUserRoles().stream()
                            .map(UserRoleEntity::getRole)
                            .map(RoleEntity::getRoleName)
                            .toList() :
                    Collections.emptyList();

            return Jwts.builder()
                    .setSubject(authEntity.getUsername())
                    .claim("userId", authEntity.getId().toString())
                    .claim("roles", roles)
                    .setId(jti)
                    .setIssuedAt(now)
                    .setExpiration(expiryDate)
                    .signWith(targetKey, SignatureAlgorithm.HS256)
                    .compact();
        }

        public Claims validateToken(String token) {

            return Jwts.parserBuilder()
                    .setSigningKey(targetKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        }

        public String extractJti(String token) {
            return validateToken(token).getId();
        }
    }
}