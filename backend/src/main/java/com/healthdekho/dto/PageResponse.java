package com.healthdekho.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** One page of results + paging info, so the frontend can show "Page 1 of 3". */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
