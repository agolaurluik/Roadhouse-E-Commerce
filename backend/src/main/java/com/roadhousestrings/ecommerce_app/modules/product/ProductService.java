package com.roadhousestrings.ecommerce_app.modules.product;


import java.util.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Service;


import com.roadhousestrings.ecommerce_app.modules.brand.Brand;
import com.roadhousestrings.ecommerce_app.modules.brand.BrandRepository;
import com.roadhousestrings.ecommerce_app.modules.category.Category;
import com.roadhousestrings.ecommerce_app.modules.category.CategoryRepository;
import com.roadhousestrings.ecommerce_app.modules.product.dto.ProductRequest;
import com.roadhousestrings.ecommerce_app.modules.product.filter.ProductFilter;
import com.roadhousestrings.ecommerce_app.shared.exception.custom.ProductNotFoundException;

import static com.roadhousestrings.ecommerce_app.modules.product.filter.ProductSpecs.*;

@Service
public class ProductService {
    
    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired 
    private CategoryRepository categoryRepository;

    public Page<Product> getAllProducts(Pageable pageable) {
        return productRepository.findAll(pageable);
    }

    public Optional<Product> getProductById(Long id) {
        return productRepository.findById(id);
    }

    public Product createProduct(ProductRequest request) {
        return createProduct(request, request.imageUrl());
    }

    public Product createProduct(ProductRequest request, String imageUrlOverride) {
        return createProduct(request, imageUrlOverride, null);
    }

    public Product createProduct(ProductRequest request, String imageUrlOverride, String imageBaseFilename) {
        Product product = new Product();
        mapRequestToProduct(request, product);
        if (imageUrlOverride != null && !imageUrlOverride.isBlank()) {
            product.setImageUrl(imageUrlOverride);
        }
        if (imageBaseFilename != null && !imageBaseFilename.isBlank()) {
            product.setImageBaseFilename(imageBaseFilename);
        }
        return productRepository.save(product);
    }

    public Product updateProduct(Long id, ProductRequest request) {
        return productRepository.findById(id).map(product -> {
            mapRequestToProduct(request, product);
            return productRepository.save(product);
        }).orElseThrow(() -> new NoSuchElementException("Product not found with id: " + id));
    }

    public void deleteProduct(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with id: " + id));

        if (product.getStockQuantity() != null && product.getStockQuantity() > 0) {
            throw new IllegalStateException("Product can be deleted only when stock quantity is 0. Set stock to 0 first.");
        }

        try {
            productRepository.deleteById(id);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException("Product cannot be hard-deleted because it is linked to existing cart/order/review records. Keep it out of stock instead.");
        } catch (EmptyResultDataAccessException ex) {
            throw new ProductNotFoundException("Product not found with id: " + id);
        }
    }

    public Page<Product> search(ProductFilter filter, Pageable pageable) {
        var spec = Specification.allOf(
                nameContains(filter.name()),
                priceBetween(filter.minPrice(), filter.maxPrice()),
                brandIn(filter.brandIds()),
                categoryIn(filter.categoryIds())
        );
        return productRepository.findAll(spec, pageable);
    }

    @org.springframework.transaction.annotation.Transactional
    public List<Product> createProducts(List<ProductRequest> requests) {
        List<Product> products = new ArrayList<>(requests.size());
        for (ProductRequest req : requests) {
            Product p = new Product();
            mapRequestToProduct(req, p);
            products.add(p);
        }
        return productRepository.saveAll(products);
    }

    private void mapRequestToProduct(ProductRequest request, Product product) {
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setImageUrl(request.imageUrl());
        product.setSalePrice(request.salePrice());
        product.setWeight(request.weight());
        product.setDimensions(request.dimensions());
        product.setSpecs(request.specs());
        
        // Initialize rating fields for new products
        if (product.getId() == null) {
            product.setAverageRating(0.0);
            product.setRatingCount(0);
        }
        
        Brand brand = brandRepository.findById(request.brandId())
                .orElseThrow(() -> new NoSuchElementException("Brand not found with id: " + request.brandId()));
        product.setBrand(brand);
        
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new NoSuchElementException("Category not found with id: " + request.categoryId()));
        product.setCategory(category);
    }
}
