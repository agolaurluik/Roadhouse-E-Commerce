package com.roadhousestrings.ecommerce_app.modules.category;

import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class CategoryService {
    
    @Autowired
    private CategoryRepository categoryRepository;

    public List <Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    public Optional<Category> getCategoryById(Long id) {
        return categoryRepository.findById(id);
    }

    public Category createCategory(Category category) {
        validateRecommendedCategory(category.getRecommendedCategoryId(), null);
        return categoryRepository.save(category);
    }

    public List<Category> createCategories(List<Category> categories) {
        for (Category category : categories) {
            validateRecommendedCategory(category.getRecommendedCategoryId(), null);
        }
        return categoryRepository.saveAll(categories);
    }

    public Category updateCategory(Long id, Category updatedCategory) {
        return categoryRepository.findById(id).map(category -> {
            category.setName(updatedCategory.getName());
            validateRecommendedCategory(updatedCategory.getRecommendedCategoryId(), id);
            category.setRecommendedCategoryId(updatedCategory.getRecommendedCategoryId());
            return categoryRepository.save(category);
        }).orElseThrow(() -> new RuntimeException("Category not found with id: " + id));
    }

    public void deleteCategory(Long id) {
        if (!categoryRepository.existsById(id)) {
            throw new RuntimeException("Category not found with id: " + id);
        }

        List<Category> linkedCategories = categoryRepository.findByRecommendedCategoryId(id);
        if (!linkedCategories.isEmpty()) {
            for (Category linkedCategory : linkedCategories) {
                linkedCategory.setRecommendedCategoryId(null);
            }
            categoryRepository.saveAll(linkedCategories);
        }

        try {
            categoryRepository.deleteById(id);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException("Category cannot be deleted because it is linked to existing products.");
        }
    }

    private void validateRecommendedCategory(Long recommendedCategoryId, Long selfCategoryId) {
        if (recommendedCategoryId == null) {
            return;
        }

        if (selfCategoryId != null && selfCategoryId.equals(recommendedCategoryId)) {
            throw new IllegalArgumentException("Recommended category must be different from the category itself.");
        }

        if (!categoryRepository.existsById(recommendedCategoryId)) {
            throw new IllegalArgumentException("Recommended category not found with id: " + recommendedCategoryId);
        }
    }
}
