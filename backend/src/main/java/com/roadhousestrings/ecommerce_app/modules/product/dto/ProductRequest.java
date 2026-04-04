package com.roadhousestrings.ecommerce_app.modules.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ProductRequest(
        
        @NotBlank String name,
        String description,
        @NotNull @Min(0) BigDecimal price,
        @NotNull @Min(0) Integer stockQuantity,
        @NotNull Long brandId,
        @NotNull Long categoryId,
        String imageUrl,
        BigDecimal salePrice,
        BigDecimal weight,
        String dimensions,
        String specs) 
        
        {}
