package com.josephhieu.auth_service.service.impl;

import com.josephhieu.auth_service.dto.response.RoleResponse;
import com.josephhieu.auth_service.entity.RoleEntity;
import com.josephhieu.auth_service.repository.RoleRepository;
import com.josephhieu.auth_service.service.RoleService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RoleServiceImpl implements RoleService {

    RoleRepository roleRepository;

    @Override
    @Transactional(readOnly = true)
    public List<RoleResponse> getAllRoles() {
        log.info("Đang truy vấn danh mục Roles từ cơ sở dữ liệu...");
        List<RoleEntity> roleEntities = roleRepository.findAll();

        return roleEntities.stream()
                .map(entity -> new RoleResponse(
                        entity.getId(),
                        entity.getRoleName(),
                        entity.getDescription()
                ))
                .toList();
    }
}
