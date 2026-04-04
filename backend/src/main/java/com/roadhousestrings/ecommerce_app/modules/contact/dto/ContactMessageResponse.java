package com.roadhousestrings.ecommerce_app.modules.contact.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.roadhousestrings.ecommerce_app.modules.contact.ContactMessage;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ContactMessageResponse {
    
    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private String queryType;
    private String message;
    private Long userId;
    private LocalDateTime submittedAt;
    
    @JsonProperty("isRead")
    private boolean isRead;
    
    @JsonProperty("isResolved")
    private boolean isResolved;
    
    private LocalDateTime resolvedAt;
    private String adminNotes;
    
    public static ContactMessageResponse from(ContactMessage entity) {
        ContactMessageResponse response = new ContactMessageResponse();
        response.setId(entity.getId());
        response.setFirstName(entity.getFirstName());
        response.setLastName(entity.getLastName());
        response.setEmail(entity.getEmail());
        response.setQueryType(entity.getQueryType());
        response.setMessage(entity.getMessage());
        response.setUserId(entity.getUserId());
        response.setSubmittedAt(entity.getSubmittedAt());
        response.setRead(entity.isRead());
        response.setResolved(entity.isResolved());
        response.setResolvedAt(entity.getResolvedAt());
        response.setAdminNotes(entity.getAdminNotes());
        return response;
    }
}
