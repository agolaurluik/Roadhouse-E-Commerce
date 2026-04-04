package com.roadhousestrings.ecommerce_app.modules.category;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.persistence.*;

@Entity
@JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "recommended_category_id")
    private Long recommendedCategoryId;


    public Category() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
    
    public boolean isActive() {
        return active;
    }
    public void setActive(boolean active) {
        this.active = active;
    }

    public Long getRecommendedCategoryId() {
        return recommendedCategoryId;
    }

    public void setRecommendedCategoryId(Long recommendedCategoryId) {
        this.recommendedCategoryId = recommendedCategoryId;
    }
}
