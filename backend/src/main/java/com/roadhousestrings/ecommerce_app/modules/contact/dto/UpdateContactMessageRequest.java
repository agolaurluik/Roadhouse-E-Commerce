package com.roadhousestrings.ecommerce_app.modules.contact.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class UpdateContactMessageRequest {
    @JsonProperty("isRead")
    private Boolean isRead;
    
    @JsonProperty("isResolved")
    private Boolean isResolved;
    
    private String adminNotes;
}
