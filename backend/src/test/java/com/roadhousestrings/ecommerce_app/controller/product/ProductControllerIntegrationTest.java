package com.roadhousestrings.ecommerce_app.controller.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roadhousestrings.ecommerce_app.modules.brand.Brand;
import com.roadhousestrings.ecommerce_app.modules.brand.BrandRepository;
import com.roadhousestrings.ecommerce_app.modules.category.Category;
import com.roadhousestrings.ecommerce_app.modules.category.CategoryRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.productReview.ProductReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductReviewRepository productReviewRepository;

    private Long brandId;
    private Long categoryId;

    @BeforeEach
    void setUp() {
        productReviewRepository.deleteAll();
        productRepository.deleteAll();
        brandRepository.deleteAll();
        categoryRepository.deleteAll();

        Brand brand = new Brand();
        brand.setName("Fender");
        brand.setActive(true);
        brandId = brandRepository.save(brand).getId();

        Category category = new Category();
        category.setName("Guitars");
        category.setActive(true);
        categoryId = categoryRepository.save(category).getId();
    }

    private String productJson(String name, BigDecimal price, Integer stock) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("description", "A nice instrument");
        body.put("price", price);
        body.put("salePrice", new BigDecimal("799.99"));
        body.put("stockQuantity", stock);
        body.put("brandId", brandId);
        body.put("categoryId", categoryId);
        body.put("imageUrl", "http://example.com/img.jpg");
        body.put("weight", 3.5);
        body.put("dimensions", "100x30x10");
        return objectMapper.writeValueAsString(body);
    }

    @Test
    @WithMockUser(username = "admin@x.com", roles = {"ADMIN"})
    @DisplayName("POST /api/products creates a product and returns 201")
    void createProduct_returnsCreated() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Stratocaster", BigDecimal.valueOf(999.99), 5)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.name").value("Stratocaster"))
                .andExpect(jsonPath("$.price").value(999.99))
                .andExpect(jsonPath("$.salePrice").value(799.99))
                .andExpect(jsonPath("$.stockQuantity").value(5));

        assertThat(productRepository.count()).isEqualTo(1);
    }

    @Test
    @WithMockUser(username = "user@x.com", roles = {"CUSTOMER"})
    @DisplayName("GET /api/products/{id} returns 200 for existing product")
    void getProductById_returnsOk() throws Exception {
        Product saved = seedProduct();

        mockMvc.perform(get("/api/products/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.name").value("Telecaster"));
    }

    @Test
    @WithMockUser(username = "user@x.com")
    @DisplayName("GET /api/products/{id} returns 404 for missing product")
    void getProductById_missing_returns404() throws Exception {
        mockMvc.perform(get("/api/products/{id}", 9999))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "admin@x.com", roles = {"ADMIN"})
    @DisplayName("DELETE /api/products/{id} removes product and returns 204")
    void deleteProduct_returnsNoContent() throws Exception {
        Product saved = seedProduct();
        // Set stock to 0 before deletion
        saved.setStockQuantity(0);
        productRepository.save(saved);

        mockMvc.perform(delete("/api/products/{id}", saved.getId()))
                .andExpect(status().isNoContent());

        assertThat(productRepository.findById(saved.getId())).isEmpty();
    }

    private Product seedProduct() {
        Product product = new Product();
        product.setName("Telecaster");
        product.setDescription("Classic model");
        product.setPrice(BigDecimal.valueOf(799.99));
        product.setSalePrice(BigDecimal.valueOf(699.99));
        product.setStockQuantity(8);
        product.setBrand(brandRepository.findById(brandId).orElseThrow());
        product.setCategory(categoryRepository.findById(categoryId).orElseThrow());
        product.setImageUrl("http://example.com/tel.jpg");
        product.setWeight(BigDecimal.valueOf(3.2));
        product.setDimensions("98x32x9");
        return productRepository.save(product);
    }
}
