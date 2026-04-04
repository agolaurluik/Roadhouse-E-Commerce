package com.roadhousestrings.ecommerce_app.modules.product;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.roadhousestrings.ecommerce_app.modules.product.dto.ProductRequest;
import com.roadhousestrings.ecommerce_app.modules.product.dto.ProductResponse;
import com.roadhousestrings.ecommerce_app.modules.product.filter.ProductFilter;
import com.roadhousestrings.ecommerce_app.modules.product.util.ProductSortUtil;
import com.roadhousestrings.ecommerce_app.modules.order.OrderStockReservationService;
import com.roadhousestrings.ecommerce_app.shared.exception.custom.ProductNotFoundException;
import com.roadhousestrings.ecommerce_app.shared.storage.ImageProcessingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    
    private final ProductService productService;
    private final ImageProcessingService imageProcessingService;
    private final OrderStockReservationService reservationService;

    public ProductController(ProductService productService, 
                           ImageProcessingService imageProcessingService,
                           OrderStockReservationService reservationService) {
        this.productService = productService;
        this.imageProcessingService = imageProcessingService;
        this.reservationService = reservationService;
    }

    private ProductResponse toResponseWithAvailableStock(Product product) {
        int availableStock = reservationService.getAvailableStock(product);
        return ProductResponse.from(product, availableStock);
    }

    @GetMapping
    public List<ProductResponse> getAllProducts(@PageableDefault(size = 21, page = 0) Pageable pageable) {
        return productService.getAllProducts(pageable)
                .stream().map(this::toResponseWithAvailableStock)
                .collect(Collectors.toList());
    }

    @GetMapping("/{id:\\d+}")
    public ResponseEntity<ProductResponse> getProductById (@PathVariable Long id) {
        return productService.getProductById(id)
                .map(p -> ResponseEntity.ok(toResponseWithAvailableStock(p)))
                .orElse(ResponseEntity.notFound().build());
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProductResponse> createProduct(@RequestBody ProductRequest request) {
        Product createdProduct = productService.createProduct(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ProductResponse.from(createdProduct));
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductResponse> createProductWithImage(
            @Valid @RequestPart("product") ProductRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        
        String imageUrl = request.imageUrl();
        String imageBaseFilename = null;
        
        if (image != null && !image.isEmpty()) {
            // Process image and create multiple sizes
            Map<String, String> imageFiles = imageProcessingService.storeImageWithSizes(image);
            imageBaseFilename = imageFiles.get("base");
            
            // Also construct a legacy imageUrl for backward compatibility (pointing to large image)
            String largeFilename = imageFiles.get("large");
            String url = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/uploads/")
                    .path(largeFilename)
                    .toUriString();
            imageUrl = url;
        }
        
        Product createdProduct = productService.createProduct(request, imageUrl, imageBaseFilename);
        return ResponseEntity.status(HttpStatus.CREATED).body(ProductResponse.from(createdProduct));
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @PostMapping("/bulk")
    public ResponseEntity<List<ProductResponse>> createProducts(@RequestBody List<@jakarta.validation.Valid ProductRequest> requests) {
        List<Product> created = productService.createProducts(requests);
        List<ProductResponse> body = created.stream().map(ProductResponse::from).collect(Collectors.toList());
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @PutMapping("/{id:\\d+}")
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        Product updatedProduct = productService.updateProduct(id, request);
        return ResponseEntity.ok(ProductResponse.from(updatedProduct));
    }

    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') and @adminTwoFactorAccessEvaluator.hasRequiredAccess(authentication)")
    @DeleteMapping("/{id:\\d+}")
    public ResponseEntity<?> deleteProduct(@PathVariable Long id) {
        try {
            productService.deleteProduct(id);
            return ResponseEntity.noContent().build();
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse(ex.getMessage()));
        } catch (ProductNotFoundException ex) {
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

    @GetMapping("/search")
    public Page<ProductResponse> search(
        @RequestParam(required = false) String name,
        @RequestParam(required = false) BigDecimal minPrice,
        @RequestParam(required = false) BigDecimal maxPrice,
        @RequestParam(required = false) List<Long> brandIds,
        @RequestParam(required = false) List<Long> categoryIds,
        @RequestParam(required = false) String sortBy,
        Pageable pageable) {
        
        ProductFilter filter = new ProductFilter(name, minPrice, maxPrice, brandIds, categoryIds);
        
        // Apply sorting from sortBy parameter if provided
        if (sortBy != null && !sortBy.isBlank()) {
            org.springframework.data.domain.Sort sort = ProductSortUtil.getSortFromString(sortBy);
            pageable = org.springframework.data.domain.PageRequest.of(
                pageable.getPageNumber(), 
                pageable.getPageSize(), 
                sort
            );
        }
        
        return productService.search(filter, pageable).map(this::toResponseWithAvailableStock);
    }    

}
