package com.roadhousestrings.ecommerce_app.modules.contact;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "contact_messages")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ContactMessage {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String firstName;
    
    @Column(nullable = false)
    private String lastName;
    
    @Column(nullable = false)
    private String email;
    
    @Column(nullable = false)
    private String queryType;
    
    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;
    
    @Column
    private Long userId; // nullable - can be from guest or registered user
    
    @Column(nullable = false)
    private LocalDateTime submittedAt;
    
    @Column(nullable = false)
    @JsonProperty("isRead")
    private boolean isRead = false;
    
    @Column
    @JsonProperty("isResolved")
    private boolean isResolved = false;
    
    @Column
    private LocalDateTime resolvedAt;
    
    @Column
    private String adminNotes;
    
    @PrePersist
    protected void onCreate() {
        submittedAt = LocalDateTime.now();
    }
}
