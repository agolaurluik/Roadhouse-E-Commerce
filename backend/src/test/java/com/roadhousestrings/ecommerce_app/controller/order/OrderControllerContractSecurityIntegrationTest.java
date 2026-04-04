package com.roadhousestrings.ecommerce_app.controller.order;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roadhousestrings.ecommerce_app.modules.order.Order.OrderStatus;
import com.roadhousestrings.ecommerce_app.modules.order.OrderService;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservationService;
import com.roadhousestrings.ecommerce_app.modules.order.ShippingService;
import com.roadhousestrings.ecommerce_app.modules.order.dto.CheckoutResponse;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment.PaymentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderControllerContractSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private OrderService orderService;

    @MockBean
    private ShippingService shippingService;

    @MockBean
    private OrderStockReservationService reservationService;

    @Test
    @DisplayName("POST /api/checkout returns stable response contract")
    void checkoutResponseContractIsStable() throws Exception {
        CheckoutResponse response = new CheckoutResponse(
                321L,
                "ORD-CONTRACT-321",
                OrderStatus.PENDING_PAYMENT,
                PaymentStatus.PENDING,
                Instant.parse("2026-03-26T12:15:30Z")
        );

        when(orderService.checkout(any(), eq("guest-contract-token"), isNull())).thenReturn(response);

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Guest-Token", "guest-contract-token")
                        .content(validCheckoutPayload()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(321))
                .andExpect(jsonPath("$.orderNumber").value("ORD-CONTRACT-321"))
                .andExpect(jsonPath("$.orderStatus").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.reservationExpiresAt").value("2026-03-26T12:15:30Z"));
    }

    @Test
    @DisplayName("GET /api/orders/me requires authentication")
    void listMyOrdersRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/orders/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/checkout returns 400 with fieldErrors for invalid payload")
    void checkoutValidationReturnsStructuredFieldErrors() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("email", "not-an-email");
        body.put("firstName", "");
        body.put("lastName", "Buyer");
        body.put("phone", "");
        body.put("shippingAddress", Map.of(
                "line1", "",
                "city", "",
                "region", "",
                "postalCode", "",
                "country", ""
        ));
        body.put("shippingOptionId", "");
        body.put("paymentProvider", "STRIPE");

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Guest-Token", "guest-validation-token")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors['shippingAddress.line1']").exists())
                .andExpect(jsonPath("$.fieldErrors.shippingOptionId").exists());

        verify(orderService, never()).checkout(any(), any(), any());
    }

        @Test
        @DisplayName("POST /api/checkout returns 400 for invalid phone and address formats")
        void checkoutInvalidPhoneAndAddressFormatsReturnBadRequest() throws Exception {
                Map<String, Object> body = new HashMap<>();
                body.put("email", "buyer@example.com");
                body.put("firstName", "Guest");
                body.put("lastName", "Buyer");
                body.put("phone", "invalid-phone");
                body.put("shippingAddress", Map.of(
                                "line1", "123 Test Street",
                                "city", "Springfield",
                                "region", "IL",
                                "postalCode", "12",
                                "country", "USA"
                ));
                body.put("shippingOptionId", "ship-standard");
                body.put("paymentProvider", "STRIPE");

                mockMvc.perform(post("/api/checkout")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .header("X-Guest-Token", "guest-format-token")
                                                .content(objectMapper.writeValueAsString(body)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.error").value("Bad Request"))
                                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                                .andExpect(jsonPath("$.fieldErrors['shippingAddress.postalCode']").exists())
                                .andExpect(jsonPath("$.fieldErrors['shippingAddress.country']").exists());

                verify(orderService, never()).checkout(any(), any(), any());
        }

        @Test
        @DisplayName("POST /api/checkout returns 400 when shipping address object is missing")
        void checkoutMissingShippingAddressReturnsBadRequest() throws Exception {
                Map<String, Object> body = new HashMap<>();
                body.put("email", "buyer@example.com");
                body.put("firstName", "Guest");
                body.put("lastName", "Buyer");
                body.put("phone", "+12025550123");
                body.put("shippingOptionId", "ship-standard");
                body.put("paymentProvider", "STRIPE");

                mockMvc.perform(post("/api/checkout")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .header("X-Guest-Token", "guest-no-address-token")
                                                .content(objectMapper.writeValueAsString(body)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.error").value("Bad Request"))
                                .andExpect(jsonPath("$.fieldErrors.shippingAddress").exists());

                verify(orderService, never()).checkout(any(), any(), any());
        }

    @Test
    @DisplayName("POST /api/checkout returns 400 for invalid enum in request payload")
    void checkoutInvalidEnumReturnsBadRequest() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("email", "buyer@example.com");
        body.put("firstName", "Guest");
        body.put("lastName", "Buyer");
        body.put("phone", "+12025550123");
        body.put("shippingAddress", Map.of(
                "line1", "123 Test Street",
                "city", "Springfield",
                "region", "IL",
                "postalCode", "62701",
                "country", "US"
        ));
        body.put("shippingOptionId", "ship-standard");
        body.put("paymentProvider", "NOT_A_PROVIDER");

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Guest-Token", "guest-enum-token")
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Malformed request payload"));

        verify(orderService, never()).checkout(any(), any(), any());
    }

    @Test
    @WithMockUser(username = "member@example.com", roles = {"CUSTOMER"})
    @DisplayName("POST /api/checkout ignores guest header for authenticated user")
    void checkoutAuthenticatedUsesSecurityPrincipal() throws Exception {
        CheckoutResponse response = new CheckoutResponse(
                777L,
                "ORD-AUTH-777",
                OrderStatus.PENDING_PAYMENT,
                PaymentStatus.PENDING,
                Instant.parse("2026-03-26T14:00:00Z")
        );

        when(orderService.checkout(any(), eq("guest-should-be-ignored"), eq("member@example.com"))).thenReturn(response);

        mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Guest-Token", "guest-should-be-ignored")
                        .content(validCheckoutPayload()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(777));

        verify(orderService).checkout(any(), eq("guest-should-be-ignored"), eq("member@example.com"));
    }

    private String validCheckoutPayload() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("email", "buyer@example.com");
        body.put("firstName", "Guest");
        body.put("lastName", "Buyer");
        body.put("phone", "+12025550123");
        body.put("shippingAddress", Map.of(
                "line1", "123 Test Street",
                "line2", "Suite 4",
                "city", "Springfield",
                "region", "IL",
                "postalCode", "62701",
                "country", "US"
        ));
        body.put("shippingOptionId", "ship-standard");
        body.put("paymentProvider", "STRIPE");
        return objectMapper.writeValueAsString(body);
    }
}
