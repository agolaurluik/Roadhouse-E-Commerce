package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.math.BigDecimal;

public class ShippingOptionResponse {

    private String id;
    private String name;
    private String eta;
    private BigDecimal price;
    private String currency;

    public ShippingOptionResponse(String id, String name, String eta, BigDecimal price, String currency) {
        this.id = id;
        this.name = name;
        this.eta = eta;
        this.price = price;
        this.currency = currency;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEta() {
        return eta;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency;
    }
}
