package com.example.app.dto.response;

import java.util.List;
import org.springframework.data.domain.Page;

public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages, long asOf) {

    public static <T> PageResponse<T> of(Page<T> page, long asOf) {
        return new PageResponse<>(
                page.getContent(), page.getNumber() + 1, page.getSize(), page.getTotalElements(), page.getTotalPages(),
                asOf);
    }
}
