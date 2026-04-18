package com.ecommerce.product.service;

import com.ecommerce.common.exceptions.ConflictException;
import com.ecommerce.product.domain.Category;
import com.ecommerce.product.dto.CategoryDto;
import com.ecommerce.product.repository.CategoryRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categories;

    public CategoryService(CategoryRepository categories) {
        this.categories = categories;
    }

    public List<CategoryDto> listAll() {
        return categories.findAll().stream().map(CategoryDto::from).toList();
    }

    public CategoryDto create(String name, String slug, String parentId) {
        if (categories.findBySlug(slug).isPresent()) {
            throw new ConflictException("SLUG_EXISTS", "Category slug already exists");
        }
        Category c = new Category();
        c.setName(name);
        c.setSlug(slug);
        c.setParentId(parentId);
        return CategoryDto.from(categories.save(c));
    }
}
