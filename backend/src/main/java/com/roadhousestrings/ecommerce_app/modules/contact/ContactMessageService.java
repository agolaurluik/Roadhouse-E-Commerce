package com.roadhousestrings.ecommerce_app.modules.contact;

import com.roadhousestrings.ecommerce_app.modules.contact.dto.ContactMessageRequest;
import com.roadhousestrings.ecommerce_app.modules.contact.dto.ContactMessageResponse;
import com.roadhousestrings.ecommerce_app.modules.contact.dto.UpdateContactMessageRequest;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.NoSuchElementException;

@Service
public class ContactMessageService {
    
    @Autowired
    private ContactMessageRepository contactMessageRepository;
    
    @Autowired
    private EntityManager entityManager;
    
    /**
     * Submit a new contact message
     */
    @Transactional
    public ContactMessageResponse submitMessage(ContactMessageRequest request, User user) {
        ContactMessage message = new ContactMessage();
        message.setFirstName(request.getFirstName());
        message.setLastName(request.getLastName());
        message.setEmail(request.getEmail());
        message.setQueryType(request.getQueryType());
        message.setMessage(request.getMessage());
        
        if (user != null) {
            message.setUserId(user.getId());
        }
        
        ContactMessage saved = contactMessageRepository.save(message);
        return ContactMessageResponse.from(saved);
    }
    
    /**
     * Get all messages with pagination and search
     */
    public Page<ContactMessageResponse> getAllMessages(String search, Pageable pageable) {
        Page<ContactMessage> messages;
        
        if (search != null && !search.trim().isEmpty()) {
            messages = contactMessageRepository.searchMessages(search.trim(), pageable);
        } else {
            messages = contactMessageRepository.findAll(pageable);
        }
        
        return messages.map(ContactMessageResponse::from);
    }
    
    /**
     * Get a single message by ID
     */
    public ContactMessageResponse getMessageById(Long id) {
        ContactMessage message = contactMessageRepository.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Contact message not found with id: " + id));
        return ContactMessageResponse.from(message);
    }
    
    /**
     * Update message status and notes
     */
    @Transactional
    public ContactMessageResponse updateMessage(Long id, UpdateContactMessageRequest request) {
        System.out.println("=== Updating message ID: " + id);
        System.out.println("Request: isRead=" + request.getIsRead() + ", isResolved=" + request.getIsResolved() + ", adminNotes=" + request.getAdminNotes());
        
        ContactMessage message = contactMessageRepository.findById(id)
            .orElseThrow(() -> new NoSuchElementException("Contact message not found with id: " + id));
        
        System.out.println("Before update - isRead: " + message.isRead() + ", isResolved: " + message.isResolved());
        
        if (request.getIsRead() != null) {
            message.setRead(request.getIsRead());
            System.out.println("Set isRead to: " + request.getIsRead());
        }
        
        if (request.getIsResolved() != null) {
            message.setResolved(request.getIsResolved());
            if (request.getIsResolved() && message.getResolvedAt() == null) {
                message.setResolvedAt(LocalDateTime.now());
            } else if (!request.getIsResolved()) {
                message.setResolvedAt(null);
            }
            System.out.println("Set isResolved to: " + request.getIsResolved());
        }
        
        if (request.getAdminNotes() != null) {
            message.setAdminNotes(request.getAdminNotes());
            System.out.println("Set adminNotes to: " + request.getAdminNotes());
        }
        
        System.out.println("Before save - isRead: " + message.isRead() + ", isResolved: " + message.isResolved());
        
        ContactMessage updated = contactMessageRepository.save(message);
        entityManager.flush();
        entityManager.refresh(updated);
        
        System.out.println("After save and flush - isRead: " + updated.isRead() + ", isResolved: " + updated.isResolved());
        System.out.println("=== Update complete");
        
        return ContactMessageResponse.from(updated);
    }
    
    /**
     * Delete a message
     */
    @Transactional
    public void deleteMessage(Long id) {
        if (!contactMessageRepository.existsById(id)) {
            throw new NoSuchElementException("Contact message not found with id: " + id);
        }
        contactMessageRepository.deleteById(id);
    }
    
    /**
     * Get count of unread messages
     */
    public long getUnreadCount() {
        return contactMessageRepository.countByIsReadFalse();
    }
}
