package com.roadhousestrings.ecommerce_app.modules.contact;

import com.roadhousestrings.ecommerce_app.modules.contact.dto.ContactMessageResponse;
import com.roadhousestrings.ecommerce_app.modules.contact.dto.UpdateContactMessageRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/admin/contact-messages")
@CrossOrigin(origins = {
    "http://localhost:5173",
    "https://localhost:5173",
    "http://localhost:5174",
    "https://localhost:5174"
})
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
public class AdminContactMessageController {
    
    @Autowired
    private ContactMessageService contactMessageService;
    
    /**
     * Get all contact messages with pagination and search
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getAllMessages(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "submittedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        
        Sort sort = sortDir.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();
        
        Pageable pageable = PageRequest.of(page, size, sort);
        
        Page<ContactMessageResponse> messagePage = contactMessageService.getAllMessages(search, pageable);
        
        Map<String, Object> response = Map.of(
            "messages", messagePage.getContent(),
            "currentPage", messagePage.getNumber(),
            "totalPages", messagePage.getTotalPages(),
            "totalItems", messagePage.getTotalElements()
        );
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * Get single message by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<ContactMessageResponse> getMessageById(@PathVariable Long id) {
        try {
            ContactMessageResponse message = contactMessageService.getMessageById(id);
            return ResponseEntity.ok(message);
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }
    
    /**
     * Update message status and notes
     */
    @PatchMapping("/{id}")
    public ResponseEntity<ContactMessageResponse> updateMessage(
            @PathVariable Long id,
            @RequestBody UpdateContactMessageRequest request) {
        try {
            ContactMessageResponse updated = contactMessageService.updateMessage(id, request);
            return ResponseEntity.ok(updated);
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }
    
    /**
     * Delete a message
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMessage(@PathVariable Long id) {
        try {
            contactMessageService.deleteMessage(id);
            return ResponseEntity.noContent().build();
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }
    
    /**
     * Get count of unread messages
     */
    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Long>> getUnreadCount() {
        long count = contactMessageService.getUnreadCount();
        return ResponseEntity.ok(Map.of("count", count));
    }
}
