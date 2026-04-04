package com.roadhousestrings.ecommerce_app.modules.cart.dto;

public class GuestCartTokenResponse {
	private final String guestToken;

	public GuestCartTokenResponse(String guestToken) {
		this.guestToken = guestToken;
	}

	public String getGuestToken() {
		return guestToken;
	}
}
