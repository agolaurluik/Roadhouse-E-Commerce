package com.roadhousestrings.ecommerce_app.modules.contact;

import com.roadhousestrings.ecommerce_app.modules.contact.dto.ContactMessageRequest;
import com.roadhousestrings.ecommerce_app.modules.contact.dto.ContactMessageResponse;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/contact")
@CrossOrigin(origins = {
    "http://localhost:5173",
    "https://localhost:5173",
    "http://localhost:5174",
    "https://localhost:5174"
})
public class ContactMessageController {
    
    @Autowired
    private ContactMessageService contactMessageService;
    
    /**
     * Submit a contact message (public endpoint, authenticated users optional)
     */
    @PostMapping
    public ResponseEntity<ContactMessageResponse> submitMessage(
            @Valid @RequestBody ContactMessageRequest request,
            @AuthenticationPrincipal User user) {
        
        ContactMessageResponse response = contactMessageService.submitMessage(request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
