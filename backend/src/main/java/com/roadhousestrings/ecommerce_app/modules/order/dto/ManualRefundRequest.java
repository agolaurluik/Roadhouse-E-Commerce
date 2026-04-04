package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

public class ManualRefundRequest {

	@NotNull
	private String type; // "FULL" or "PARTIAL"

	private List<RefundLineItem> items; // Required for PARTIAL

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public List<RefundLineItem> getItems() {
		return items;
	}

	public void setItems(List<RefundLineItem> items) {
		this.items = items;
	}

	public static class RefundLineItem {
		private Long orderItemId;
		private Integer quantity;

		public Long getOrderItemId() {
			return orderItemId;
		}

		public void setOrderItemId(Long orderItemId) {
			this.orderItemId = orderItemId;
		}

		public Integer getQuantity() {
			return quantity;
		}

		public void setQuantity(Integer quantity) {
			this.quantity = quantity;
		}
	}
}
