package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.roadhousestrings.ecommerce_app.modules.order.Order.OrderStatus;

public class OrderResponse {

    private Long id;
    private String orderNumber;
    private OrderStatus status;
    private String email;
    private String firstName;
    private String lastName;
    private String phone;
    private AddressRequest shippingAddress;
    private String shippingOptionName;
    private String shippingEta;
    private BigDecimal shippingCost;
    private BigDecimal subtotal;
    private BigDecimal total;
    private String currency;
    private Instant createdAt;
    private List<OrderItemResponse> items;

    public OrderResponse(Long id, String orderNumber, OrderStatus status, String email, String firstName,
            String lastName, String phone, AddressRequest shippingAddress, String shippingOptionName,
            String shippingEta, BigDecimal shippingCost, BigDecimal subtotal, BigDecimal total, String currency,
            Instant createdAt, List<OrderItemResponse> items) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.status = status;
        this.email = email;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.shippingAddress = shippingAddress;
        this.shippingOptionName = shippingOptionName;
        this.shippingEta = shippingEta;
        this.shippingCost = shippingCost;
        this.subtotal = subtotal;
        this.total = total;
        this.currency = currency;
        this.createdAt = createdAt;
        this.items = items;
    }

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getEmail() {
        return email;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhone() {
        return phone;
    }

    public AddressRequest getShippingAddress() {
        return shippingAddress;
    }

    public String getShippingOptionName() {
        return shippingOptionName;
    }

    public String getShippingEta() {
        return shippingEta;
    }

    public BigDecimal getShippingCost() {
        return shippingCost;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public String getCurrency() {
        return currency;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<OrderItemResponse> getItems() {
        return items;
    }
}
