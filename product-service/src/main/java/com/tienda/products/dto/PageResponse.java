package com.tienda.products.dto;

import org.springframework.data.domain.Page;

import java.util.List;

// Respuesta propia para no exponer el objeto Page de Spring tal cual
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <T> PageResponse<T> from(Page<T> source) {
        return new PageResponse<>(
                source.getContent(),
                source.getNumber(),
                source.getSize(),
                source.getTotalElements(),
                source.getTotalPages()
        );
    }
}