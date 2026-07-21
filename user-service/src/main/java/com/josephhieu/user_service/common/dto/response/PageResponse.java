package com.josephhieu.user_service.common.dto.response;

import java.util.List;

public record PageResponse<T>(
        int currentPage,
        int totalPages,
        long totalElements,
        int pageSize,
        List<T> data
) {}
