package com.roadhousestrings.ecommerce_app.modules.brand;

import java.util.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class BrandService {
    
    @Autowired
    private BrandRepository brandRepository;

    public List<Brand> getAllBrands() {
        return brandRepository.findAll();
    }

    public Optional<Brand> getBrandById(Long id) {
        return brandRepository.findById(id);
    }

    public Brand createBrand(Brand brand) {
        if (brand.getActive() == null) {
            brand.setActive(true);
        }
        return brandRepository.save(brand);
    }

    public List<Brand> createBrands(List<Brand> brands) {
        for (Brand b : brands) {
            if (b.getActive() == null) {
                b.setActive(true);
            }
        }
        return brandRepository.saveAll(brands);
    }

    public Brand updateBrand(Long id, Brand updatedBrand) {
        return brandRepository.findById(id).map(brand -> {
            brand.setName(updatedBrand.getName());
            return brandRepository.save(brand);
        }).orElseThrow(() -> new NoSuchElementException("Brand not found with id: " + id));
    
    }
    
    public void deleteBrand(Long id) {
        if (!brandRepository.existsById(id)) {
            throw new NoSuchElementException("Brand not found with id: " + id);
        }

        try {
            brandRepository.deleteById(id);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException("Brand cannot be deleted because it is linked to existing products.");
        }
    }
    

}
