package com.ticketblitz.common.dto;

import org.springframework.data.domain.Page;

public final class SpringPageMapper {

    private SpringPageMapper() {
    }

    public static <T> PageResponse<T> toPageResponse(Page<T> springPage) {
        return PageResponse.<T>builder()
                .items(springPage.getContent())
                .page(springPage.getNumber())
                .size(springPage.getSize())
                .totalElements(springPage.getTotalElements())
                .totalPages(springPage.getTotalPages())
                .hasNext(springPage.hasNext())
                .build();
    }
}
