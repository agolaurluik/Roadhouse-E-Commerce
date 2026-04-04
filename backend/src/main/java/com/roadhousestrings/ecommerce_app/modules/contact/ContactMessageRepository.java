package com.roadhousestrings.ecommerce_app.modules.contact;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ContactMessageRepository extends JpaRepository<ContactMessage, Long> {
    
    @Query("SELECT cm FROM ContactMessage cm WHERE " +
           "LOWER(cm.firstName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(cm.lastName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(cm.email) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           "LOWER(cm.message) LIKE LOWER(CONCAT('%', :search, '%'))")
    Page<ContactMessage> searchMessages(@Param("search") String search, Pageable pageable);
    
    long countByIsReadFalse();
    
    Page<ContactMessage> findByIsResolved(boolean isResolved, Pageable pageable);
}
