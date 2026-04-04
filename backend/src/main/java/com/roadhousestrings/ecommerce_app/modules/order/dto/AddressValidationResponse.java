package com.roadhousestrings.ecommerce_app.modules.order.dto;

import java.util.List;

public class AddressValidationResponse {

    private boolean valid;
    private String formattedAddress;
    private List<String> warnings;

    public AddressValidationResponse(boolean valid, String formattedAddress, List<String> warnings) {
        this.valid = valid;
        this.formattedAddress = formattedAddress;
        this.warnings = warnings;
    }

    public boolean isValid() {
        return valid;
    }

    public String getFormattedAddress() {
        return formattedAddress;
    }

    public List<String> getWarnings() {
        return warnings;
    }
}
