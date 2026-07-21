package com.josephhieu.auth_service.config;

import com.josephhieu.auth_service.entity.AuthEntity;
import com.josephhieu.auth_service.exception.AppException;
import com.josephhieu.auth_service.exception.ErrorCode;
import com.josephhieu.auth_service.repository.AuthRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final SecurityConfig.JwtProvider jwtProvider;
    private final AuthRepository authRepository;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader =
                request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authHeader != null &&
                authHeader.startsWith("Bearer ")) {

            String token = authHeader.substring(7);

            try {

                Claims claims =
                        jwtProvider.validateToken(token);

                String userId = claims.get("userId").toString();

                AuthEntity authEntity = authRepository.findById(UUID.fromString(userId))
                                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));

                if (!authEntity.getIsActive()) {
                    throw new AppException(ErrorCode.ACCOUNT_DISABLED);
                }

                String tokenJti = claims.getId();

                if (authEntity.getCurrentJti() == null ||
                        !authEntity.getCurrentJti().equals(tokenJti)) {

                    throw new AppException(ErrorCode.UNAUTHENTICATED);
                }

                List<SimpleGrantedAuthority> authorities =
                        ((List<String>) claims.get("roles"))
                                .stream()
                                .map(SimpleGrantedAuthority::new)
                                .toList();

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                userId,
                                null,
                                authorities
                        );

                SecurityContextHolder
                        .getContext()
                        .setAuthentication(authentication);

            } catch (Exception ex) {

                SecurityContextHolder.clearContext();

                log.warn(
                        "JWT không hợp lệ: {}",
                        ex.getMessage()
                );

                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");

                response.getWriter().write("""
                    {
                      "code":1002,
                      "message":"Token không hợp lệ hoặc đã hết hạn"
                    }
                    """);

                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
