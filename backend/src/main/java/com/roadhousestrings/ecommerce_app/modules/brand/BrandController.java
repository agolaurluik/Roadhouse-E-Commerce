package com.roadhousestrings.ecommerce_app.modules.brand;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/brands")
public class BrandController {

    private final BrandService brandService;
    
    public BrandController(BrandService brandService) {
        this.brandService = brandService;
    }
    
    @GetMapping
    public List<Brand> getAllBrands() {
        return brandService.getAllBrands();
    }

    @GetMapping("/{id:\\d+}")
    public Brand getBrandById(@PathVariable Long id) {
        return brandService.getBrandById(id).orElse(null);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @PostMapping
    public Brand createBrand(@RequestBody Brand brand) {
        return brandService.createBrand(brand);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @PostMapping("/bulk")
    public List<Brand> createBrands(@RequestBody List<Brand> brands) {
        return brandService.createBrands(brands);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @PutMapping("/{id:\\d+}")
    public Brand updateBrand(@RequestBody Brand brand, @PathVariable Long id) {
        return brandService.updateBrand(id, brand); 
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @DeleteMapping("/{id:\\d+}")
    public ResponseEntity<?> deleteBrand(@PathVariable Long id) {
        try {
            brandService.deleteBrand(id);
            return ResponseEntity.noContent().build();
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(ex.getMessage()));
        }
    }

    static class ErrorResponse {
        private String message;

        public ErrorResponse(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

}
