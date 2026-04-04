package com.roadhousestrings.ecommerce_app.modules.product;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {
    
    /**
     * Finds a product by ID with a pessimistic write lock.
     * Use this when you need to read and update stock quantity to prevent race conditions.
     * The lock is held until the transaction commits/rolls back.
     * 
     * @param id Product ID
     * @return Optional containing the locked product
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);
    
    /**
     * Find multiple products with pessimistic locks.
     * Useful for batch stock operations to prevent concurrent modifications.
     * 
     * @param ids List of product IDs to lock
     * @return List of locked products
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id IN :ids")
    List<Product> findByIdsForUpdate(@Param("ids") List<Long> ids);
}
