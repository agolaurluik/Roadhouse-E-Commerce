package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.math.BigDecimal;

public class ManualRefundResponse {

	private Long orderId;
	private String type;
	private BigDecimal refundAmount;
	private String currency;
	private String status;
	private String message;

	public ManualRefundResponse() {
	}

	public ManualRefundResponse(Long orderId, String type, BigDecimal refundAmount, String currency) {
		this.orderId = orderId;
		this.type = type;
		this.refundAmount = refundAmount;
		this.currency = currency;
		this.status = "SUCCESS";
	}

	public Long getOrderId() {
		return orderId;
	}

	public void setOrderId(Long orderId) {
		this.orderId = orderId;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public BigDecimal getRefundAmount() {
		return refundAmount;
	}

	public void setRefundAmount(BigDecimal refundAmount) {
		this.refundAmount = refundAmount;
	}

	public String getCurrency() {
		return currency;
	}

	public void setCurrency(String currency) {
		this.currency = currency;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}
}
