package com.roadhousestrings.ecommerce_app.shared.exception.custom;

public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(String message) {
        super(message);
    }
    
    // %s - product name, %d - available stock, %d - requested quantity
    public InsufficientStockException(String productName, int availableStock, int requestedQuantity) {
        super(String.format("Insufficient stock for %s: available %d, requested %d", productName, availableStock, requestedQuantity));
    }
    
}
