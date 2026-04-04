package com.roadhousestrings.ecommerce_app.shared.exception.custom;


public class CategoryNotFoundException extends ResourceNotFoundException {
    public CategoryNotFoundException(Long id) {
        super("Category", id);
    }
    

}
