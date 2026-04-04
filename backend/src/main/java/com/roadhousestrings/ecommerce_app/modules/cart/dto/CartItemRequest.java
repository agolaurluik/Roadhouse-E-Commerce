package com.roadhousestrings.ecommerce_app.modules.cart.dto;

public class CartItemRequest {

    private Long productId;
    private int quantity;

    public CartItemRequest() {
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }
}
