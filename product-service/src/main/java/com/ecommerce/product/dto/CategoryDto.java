package com.ecommerce.product.dto;

import com.ecommerce.product.domain.Category;

import java.util.List;

public record CategoryDto(
        String id,
        String name,
        String slug,
        String parentId,
        List<String> path,
        int displayOrder) {

    public static CategoryDto from(Category c) {
        return new CategoryDto(c.getId(), c.getName(), c.getSlug(),
                c.getParentId(), c.getPath(), c.getDisplayOrder());
    }
}
