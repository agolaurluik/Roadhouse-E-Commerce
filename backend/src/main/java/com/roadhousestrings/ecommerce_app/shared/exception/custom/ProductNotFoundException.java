package com.roadhousestrings.ecommerce_app.shared.exception.custom;

public class ProductNotFoundException extends ResourceNotFoundException {
    public ProductNotFoundException(Long id) {
        super("Product", id);
    }
    
    public ProductNotFoundException(String message) {
        super(message);
    }
}
