package com.roadhousestrings.ecommerce_app.modules.payment;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

@DisplayName("Payment sensitive field protection")
class PaymentSensitiveFieldsTest {

    @Test
    @DisplayName("setting payment intent updates normalized value and lookup hash")
    void settingPaymentIntentUpdatesLookupHash() {
        Payment payment = new Payment();

        payment.setPaymentIntentId("  pi_12345  ");

        assertThat(payment.getPaymentIntentId()).isEqualTo("pi_12345");
        assertThat(payment.getPaymentIntentLookupHash())
                .isEqualTo(SensitiveDataProtection.opaqueLookupHash("payment-intent", "pi_12345"));
    }

    @Test
    @DisplayName("blank failure reason is normalized to null")
    void blankFailureReasonBecomesNull() {
        Payment payment = new Payment();

        payment.setFailureReason("   ");

        assertThat(payment.getFailureReason()).isNull();
    }
}
