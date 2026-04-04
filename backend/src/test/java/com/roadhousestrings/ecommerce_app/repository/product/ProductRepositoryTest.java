package com.roadhousestrings.ecommerce_app.repository.product;

import com.roadhousestrings.ecommerce_app.modules.brand.Brand;
import com.roadhousestrings.ecommerce_app.modules.brand.BrandRepository;
import com.roadhousestrings.ecommerce_app.modules.category.Category;
import com.roadhousestrings.ecommerce_app.modules.category.CategoryRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static com.roadhousestrings.ecommerce_app.modules.product.filter.ProductSpecs.*;
import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.data.jpa.domain.Specification;

@DataJpaTest
@ActiveProfiles("test")
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    private Brand brand;
    private Category category;

    @BeforeEach
    void setup() {
        productRepository.deleteAll();
        brandRepository.deleteAll();
        categoryRepository.deleteAll();

        brand = new Brand();
        brand.setName("Fender");
        brand.setActive(true);
        brand = brandRepository.save(brand);

        category = new Category();
        category.setName("Guitars");
        category.setActive(true);
        category = categoryRepository.save(category);
    }

    @Test
    @DisplayName("save and findById persist and retrieve a product")
    void saveAndFind() {
        Product saved = productRepository.save(buildProduct("Strat", BigDecimal.valueOf(999.99), 5));

        Product found = productRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getName()).isEqualTo("Strat");
        assertThat(found.getPrice()).isEqualTo(BigDecimal.valueOf(999.99));
        assertThat(found.getBrand().getId()).isEqualTo(brand.getId());
        assertThat(found.getCategory().getId()).isEqualTo(category.getId());
    }

    @Test
    @DisplayName("update stock quantity is persisted")
    void updateStock() {
        Product saved = productRepository.save(buildProduct("Tele", BigDecimal.valueOf(799.99), 3));

        saved.setStockQuantity(10);
        productRepository.save(saved);

        Product reloaded = productRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getStockQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("deleteById removes the product")
    void deleteProduct() {
        Product saved = productRepository.save(buildProduct("Jazzmaster", BigDecimal.valueOf(899.99), 2));

        productRepository.deleteById(saved.getId());

        assertThat(productRepository.findById(saved.getId())).isEmpty();
    }

    @Test
    @DisplayName("specification filtering by name, price, brand, category")
    void specFiltering() {
        productRepository.save(buildProduct("Telecaster", BigDecimal.valueOf(799.99), 5));
        productRepository.save(buildProduct("Stratocaster", BigDecimal.valueOf(1200.00), 5));
        productRepository.save(buildProduct("Bass", BigDecimal.valueOf(499.00), 5));

        Specification<Product> spec = Specification.allOf(
                nameContains("caster"),
                priceBetween(BigDecimal.valueOf(700), BigDecimal.valueOf(1000)),
                brandIn(List.of(brand.getId())),
                categoryIn(List.of(category.getId()))
        );

        List<Product> results = productRepository.findAll(spec);

        assertThat(results)
                .hasSize(1)
                .first()
                .extracting(Product::getName)
                .isEqualTo("Telecaster");
    }

    @Test
    @DisplayName("findByIdForUpdate acquires pessimistic lock on product")
    void findByIdForUpdateWithLock() {
        Product saved = productRepository.save(buildProduct("Locked Guitar", BigDecimal.valueOf(999.99), 10));

        // This should succeed and acquire a pessimistic write lock
        Product lockedProduct = productRepository.findByIdForUpdate(saved.getId()).orElseThrow();

        assertThat(lockedProduct.getId()).isEqualTo(saved.getId());
        assertThat(lockedProduct.getName()).isEqualTo("Locked Guitar");
        assertThat(lockedProduct.getStockQuantity()).isEqualTo(10);
    }

    @Test
    @DisplayName("findByIdsForUpdate acquires pessimistic locks on multiple products")
    void findByIdsForUpdateWithLocks() {
        Product product1 = productRepository.save(buildProduct("Guitar 1", BigDecimal.valueOf(999.99), 10));
        Product product2 = productRepository.save(buildProduct("Guitar 2", BigDecimal.valueOf(899.99), 5));
        Product product3 = productRepository.save(buildProduct("Guitar 3", BigDecimal.valueOf(1099.99), 8));

        List<Product> lockedProducts = productRepository.findByIdsForUpdate(List.of(product1.getId(), product2.getId()));

        assertThat(lockedProducts)
                .hasSize(2)
                .extracting(Product::getName)
                .containsExactlyInAnyOrder("Guitar 1", "Guitar 2");
    }

    private Product buildProduct(String name, BigDecimal price, int stock) {
        Product p = new Product();
        p.setName(name);
        p.setDescription("desc");
        p.setPrice(price);
        p.setSalePrice(price.subtract(BigDecimal.valueOf(100)));
        p.setStockQuantity(stock);
        p.setBrand(brand);
        p.setCategory(category);
        p.setImageUrl("http://example.com/img.jpg");
        p.setWeight(BigDecimal.ONE);
        p.setDimensions("10x10x10");
        return p;
    }
}