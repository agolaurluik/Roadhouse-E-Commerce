package com.roadhousestrings.ecommerce_app.modules.payment;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.roadhousestrings.ecommerce_app.shared.security.SensitiveDataProtection;

@DisplayName("Refund sensitive field protection")
class RefundSensitiveFieldsTest {

    @Test
    @DisplayName("setting transaction id updates normalized value and lookup hash")
    void settingTransactionIdUpdatesLookupHash() {
        Refund refund = new Refund();

        refund.setPaymentTransactionId("  pi_ref_987  ");

        assertThat(refund.getPaymentTransactionId()).isEqualTo("pi_ref_987");
        assertThat(refund.getPaymentTransactionLookupHash())
                .isEqualTo(SensitiveDataProtection.opaqueLookupHash("payment-transaction", "pi_ref_987"));
    }

    @Test
    @DisplayName("blank reason and createdBy are normalized to null")
    void blankReasonAndCreatedByBecomeNull() {
        Refund refund = new Refund();

        refund.setReason("   ");
        refund.setCreatedBy("  ");

        assertThat(refund.getReason()).isNull();
        assertThat(refund.getCreatedBy()).isNull();
    }
}
