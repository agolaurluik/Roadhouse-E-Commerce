package com.roadhousestrings.ecommerce_app.service.product;

import com.roadhousestrings.ecommerce_app.modules.brand.Brand;
import com.roadhousestrings.ecommerce_app.modules.brand.BrandRepository;
import com.roadhousestrings.ecommerce_app.modules.category.Category;
import com.roadhousestrings.ecommerce_app.modules.category.CategoryRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.product.ProductService;
import com.roadhousestrings.ecommerce_app.modules.product.dto.ProductRequest;
import com.roadhousestrings.ecommerce_app.modules.product.filter.ProductFilter;
import com.roadhousestrings.ecommerce_app.shared.exception.custom.ProductNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.dao.EmptyResultDataAccessException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private BrandRepository brandRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private ProductService productService;

    private Brand buildBrand() {
        Brand brand = new Brand();
        brand.setId(1L);
        brand.setName("Gibson");
        return brand;
    }

    private Category buildCategory() {
        Category category = new Category();
        category.setId(1L);
        category.setName("Guitars");
        return category;
    }

    private Product buildProduct(String name) {
        Product product = new Product();
        product.setId(1L);
        product.setName(name);
        product.setDescription("A quality instrument");
        product.setPrice(new BigDecimal("299.99"));
        product.setSalePrice(new BigDecimal("249.99"));
        product.setStockQuantity(10);
        product.setImageUrl("http://example.com/image.jpg");
        product.setBrand(buildBrand());
        product.setCategory(buildCategory());
        return product;
    }

    private ProductRequest buildProductRequest(Long brandId, Long categoryId) {
        return new ProductRequest(
                "Les Paul",
                "A quality instrument",
                new BigDecimal("299.99"),
                10,
                brandId,
                categoryId,
                "http://example.com/image.jpg",
            new BigDecimal("249.99"),
                new BigDecimal("5.0"),
                "30x10x5 cm",
                null
        );
    }

    @Test
    @DisplayName("getAllProducts returns paginated products")
    void getAllProductsSuccess() {
        Pageable pageable = PageRequest.of(0, 10);
        Product product = buildProduct("Les Paul");
        Page<Product> expectedPage = new PageImpl<>(List.of(product), pageable, 1);
        when(productRepository.findAll(pageable)).thenReturn(expectedPage);

        Page<Product> result = productService.getAllProducts(pageable);

        assertThat(result).isNotEmpty();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Les Paul");
        verify(productRepository).findAll(pageable);
    }

    @Test
    @DisplayName("getProductById returns product when it exists")
    void getProductByIdSuccess() {
        Product product = buildProduct("Les Paul");
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        Optional<Product> result = productService.getProductById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Les Paul");
        verify(productRepository).findById(1L);
    }

    @Test
    @DisplayName("getProductById returns empty when product not found")
    void getProductByIdNotFound() {
        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        Optional<Product> result = productService.getProductById(999L);

        assertThat(result).isEmpty();
        verify(productRepository).findById(999L);
    }

    @Test
    @DisplayName("createProduct saves product with brand and category")
    void createProductSuccess() {
        Brand brand = buildBrand();
        Category category = buildCategory();
        ProductRequest request = buildProductRequest(1L, 1L);

        when(brandRepository.findById(1L)).thenReturn(Optional.of(brand));
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product p = invocation.getArgument(0);
            p.setId(1L);
            return p;
        });

        Product result = productService.createProduct(request);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("Les Paul");
        assertThat(result.getPrice()).isEqualTo(new BigDecimal("299.99"));
        assertThat(result.getSalePrice()).isEqualTo(new BigDecimal("249.99"));
        assertThat(result.getBrand().getId()).isEqualTo(1L);
        assertThat(result.getCategory().getId()).isEqualTo(1L);

        verify(brandRepository).findById(1L);
        verify(categoryRepository).findById(1L);
        verify(productRepository).save(any(Product.class));
    }

    @Test
    @DisplayName("createProduct throws when brand not found")
    void createProductBrandNotFound() {
        ProductRequest request = buildProductRequest(999L, 1L);
        when(brandRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.createProduct(request))
                .isInstanceOf(java.util.NoSuchElementException.class)
                .hasMessageContaining("Brand not found");

        verify(brandRepository).findById(999L);
    }

    @Test
    @DisplayName("createProduct throws when category not found")
    void createProductCategoryNotFound() {
        Brand brand = buildBrand();
        ProductRequest request = buildProductRequest(1L, 999L);
        when(brandRepository.findById(1L)).thenReturn(Optional.of(brand));
        when(categoryRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.createProduct(request))
                .isInstanceOf(java.util.NoSuchElementException.class)
                .hasMessageContaining("Category not found");

        verify(categoryRepository).findById(999L);
    }

    @Test
    @DisplayName("updateProduct modifies existing product")
    void updateProductSuccess() {
        Product existing = buildProduct("Old Name");
        Brand brand = buildBrand();
        Category category = buildCategory();
        ProductRequest request = new ProductRequest(
                "New Name",
                "Updated description",
                new BigDecimal("399.99"),
                5,
                1L,
                1L,
                "http://example.com/new.jpg",
            new BigDecimal("349.99"),
                null,
                null,
                null
        );

        when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(brandRepository.findById(1L)).thenReturn(Optional.of(brand));
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.save(any(Product.class))).thenReturn(existing);

        Product result = productService.updateProduct(1L, request);

        assertThat(result.getName()).isEqualTo("New Name");
        assertThat(result.getDescription()).isEqualTo("Updated description");
        assertThat(result.getPrice()).isEqualTo(new BigDecimal("399.99"));
        assertThat(result.getSalePrice()).isEqualTo(new BigDecimal("349.99"));
        assertThat(result.getStockQuantity()).isEqualTo(5);

        verify(productRepository).findById(1L);
        verify(productRepository).save(any(Product.class));
    }

    @Test
    @DisplayName("updateProduct throws when product not found")
    void updateProductNotFound() {
        ProductRequest request = buildProductRequest(1L, 1L);
        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.updateProduct(999L, request))
                .isInstanceOf(java.util.NoSuchElementException.class)
                .hasMessageContaining("Product not found");

        verify(productRepository).findById(999L);
    }

    @Test
    @DisplayName("deleteProduct removes product by id")
    void deleteProductSuccess() {
        Product product = buildProduct("Test Product");
        product.setId(1L);
        product.setStockQuantity(0); // Must be 0 to delete
        
        when(productRepository.findById(1L)).thenReturn(Optional.of(product));

        productService.deleteProduct(1L);

        verify(productRepository).findById(1L);
        verify(productRepository).deleteById(1L);
    }

    @Test
    @DisplayName("deleteProduct throws ProductNotFoundException when not found")
    void deleteProductNotFound() {
        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.deleteProduct(999L))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining("Product not found with id: 999");

        verify(productRepository).findById(999L);
    }

    @Test
    @DisplayName("search filters products by specification")
    void searchSuccess() {
        Pageable pageable = PageRequest.of(0, 10);
        Product product = buildProduct("Les Paul");
        Page<Product> expectedPage = new PageImpl<>(List.of(product), pageable, 1);

        when(productRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(expectedPage);

        ProductFilter filter = new ProductFilter(
                "Les Paul",
                new BigDecimal("100.00"),
                new BigDecimal("500.00"),
                List.of(1L),
                List.of(1L)
        );

        Page<Product> result = productService.search(filter, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getName()).isEqualTo("Les Paul");

        verify(productRepository).findAll(any(Specification.class), eq(pageable));
    }

    @Test
    @DisplayName("createProducts batch saves multiple products")
    void createProductsSuccess() {
        Brand brand = buildBrand();
        Category category = buildCategory();
        List<ProductRequest> requests = List.of(
                buildProductRequest(1L, 1L),
                buildProductRequest(1L, 1L)
        );

        when(brandRepository.findById(1L)).thenReturn(Optional.of(brand));
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
        when(productRepository.saveAll(any(List.class))).thenAnswer(invocation -> {
            List<Product> products = invocation.getArgument(0);
            for (int i = 0; i < products.size(); i++) {
                products.get(i).setId((long) (i + 1));
            }
            return products;
        });

        List<Product> result = productService.createProducts(requests);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getName()).isEqualTo("Les Paul");
        assertThat(result.get(1).getName()).isEqualTo("Les Paul");

        verify(productRepository).saveAll(any(List.class));
    }

    @Test
    @DisplayName("createProducts with empty list returns empty list")
    void createProductsEmptyList() {
        when(productRepository.saveAll(any(List.class))).thenReturn(new ArrayList<>());

        List<Product> result = productService.createProducts(new ArrayList<>());

        assertThat(result).isEmpty();
    }
}