package com.roadhousestrings.ecommerce_app.shared.exception.custom;

public class BrandNotFoundException extends ResourceNotFoundException {
    public BrandNotFoundException(Long id) {
        super("Brand", id);
    }
}
