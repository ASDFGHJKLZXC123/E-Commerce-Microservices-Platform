package com.ecommerce.common.dto;

import java.util.List;

public record PageResponse<T>(List<T> items, String nextCursor, boolean hasMore, long total) {
    public static <T> PageResponse<T> of(List<T> items, String nextCursor, boolean hasMore) {
        return new PageResponse<>(items, nextCursor, hasMore, items.size());
    }
}
