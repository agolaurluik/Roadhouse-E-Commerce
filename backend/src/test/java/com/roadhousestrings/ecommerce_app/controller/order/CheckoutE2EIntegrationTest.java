package com.roadhousestrings.ecommerce_app.controller.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roadhousestrings.ecommerce_app.modules.brand.Brand;
import com.roadhousestrings.ecommerce_app.modules.brand.BrandRepository;
import com.roadhousestrings.ecommerce_app.modules.category.Category;
import com.roadhousestrings.ecommerce_app.modules.category.CategoryRepository;
import com.roadhousestrings.ecommerce_app.modules.order.DeliveryOption;
import com.roadhousestrings.ecommerce_app.modules.order.DeliveryOptionRepository;
import com.roadhousestrings.ecommerce_app.modules.order.Order;
import com.roadhousestrings.ecommerce_app.modules.order.OrderRepository;
import com.roadhousestrings.ecommerce_app.modules.payment.Payment;
import com.roadhousestrings.ecommerce_app.modules.payment.PaymentRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.shared.utils.EmailService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.listener.direct.auto-startup=false",
        "spring.rabbitmq.dynamic=false"
})
@Transactional
class CheckoutE2EIntegrationTest {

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
    private DeliveryOptionRepository deliveryOptionRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private PaymentRepository paymentRepository;

        @Autowired
        private UserRepository userRepository;

        @MockBean
        private EmailService emailService;

    private Product product;

    @BeforeEach
    void setUp() {
        Brand brand = new Brand();
        brand.setName("Roadhouse Strings");
        brand.setActive(true);
        brand = brandRepository.save(brand);

        Category category = new Category();
        category.setName("Guitars");
        category.setActive(true);
        category = categoryRepository.save(category);

        product = new Product();
        product.setName("Stratocaster Test Guitar");
        product.setDescription("E2E test product");
        product.setPrice(new BigDecimal("499.99"));
        product.setStockQuantity(25);
        product.setBrand(brand);
        product.setCategory(category);
        product.setImageUrl("https://example.com/guitar.png");
        product = productRepository.save(product);

        DeliveryOption option = new DeliveryOption();
        option.setCode("ship-e2e");
        option.setName("E2E Standard Delivery");
        option.setEta("3-5 business days");
        option.setPrice(new BigDecimal("9.99"));
        option.setCurrency("USD");
        option.setActive(true);
        deliveryOptionRepository.save(option);
    }

    @Test
    @DisplayName("Guest checkout E2E: create cart, add item, reserve, checkout, and track order")
    void guestCheckoutEndToEnd() throws Exception {
        MvcResult guestCartResult = mockMvc.perform(post("/api/cart/guest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.guestToken").isString())
                .andReturn();

        @SuppressWarnings("unchecked")
        String guestToken = ((Map<String, Object>) objectMapper.readValue(
                guestCartResult.getResponse().getContentAsString(),
                Map.class)).get("guestToken").toString();

        Map<String, Object> addItemBody = new HashMap<>();
        addItemBody.put("productId", product.getId());
        addItemBody.put("quantity", 2);

        mockMvc.perform(post("/api/cart/guest/items")
                        .header("X-Guest-Token", guestToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addItemBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items[0].product.id").value(product.getId()))
                .andExpect(jsonPath("$.items[0].quantity").value(2));

        mockMvc.perform(post("/api/checkout/reserve")
                        .header("X-Guest-Token", guestToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").exists());

        Map<String, Object> checkoutBody = new HashMap<>();
        checkoutBody.put("email", "guest.e2e@example.com");
        checkoutBody.put("firstName", "Guest");
        checkoutBody.put("lastName", "Buyer");
        checkoutBody.put("phone", "+12025550123");
        checkoutBody.put("shippingAddress", Map.of(
                "line1", "123 Main St",
                "line2", "Apt 4B",
                "city", "Austin",
                "region", "TX",
                "postalCode", "73301",
                "country", "US"));
        checkoutBody.put("shippingOptionId", "ship-e2e");
        checkoutBody.put("paymentProvider", "STRIPE");

        MvcResult checkoutResult = mockMvc.perform(post("/api/checkout")
                        .header("X-Guest-Token", guestToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkoutBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").isNumber())
                .andExpect(jsonPath("$.orderNumber").isString())
                .andExpect(jsonPath("$.orderStatus").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.reservationExpiresAt").exists())
                .andReturn();

        @SuppressWarnings("unchecked")
        Map<String, Object> checkoutResponse = objectMapper.readValue(
                checkoutResult.getResponse().getContentAsString(),
                Map.class);

        Long orderId = ((Number) checkoutResponse.get("orderId")).longValue();
        String orderNumber = checkoutResponse.get("orderNumber").toString();

        Order savedOrder = orderRepository.findById(orderId).orElseThrow();
        Payment savedPayment = paymentRepository.findByOrderId(orderId).orElseThrow();

        assertThat(savedOrder.getStatus()).isEqualTo(Order.OrderStatus.PENDING_PAYMENT);
        assertThat(savedOrder.getEmail()).isEqualTo("guest.e2e@example.com");
        assertThat(savedOrder.getSubtotal()).isEqualByComparingTo(new BigDecimal("999.98"));
        assertThat(savedOrder.getShippingCost()).isEqualByComparingTo(new BigDecimal("9.99"));
        assertThat(savedOrder.getTotal()).isEqualByComparingTo(new BigDecimal("1009.97"));

        assertThat(savedPayment.getStatus()).isEqualTo(Payment.PaymentStatus.PENDING);
        assertThat(savedPayment.getAmount()).isEqualByComparingTo(new BigDecimal("1009.97"));
        assertThat(savedPayment.getCurrency()).isEqualTo("USD");

        mockMvc.perform(get("/api/orders/track")
                        .param("orderNumber", orderNumber)
                        .param("email", "guest.e2e@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNumber").value(orderNumber))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.email").value("guest.e2e@example.com"));
    }

    @Test
    @WithMockUser(username = "member.e2e@example.com", roles = "CUSTOMER")
    @DisplayName("Authenticated checkout E2E: add item, reserve, checkout, and verify user-linked order")
    void authenticatedCheckoutEndToEnd() throws Exception {
        User user = new User();
        user.setFirstName("Member");
        user.setLastName("Buyer");
        user.setEmail("member.e2e@example.com");
        user.setPasswordHash("hashed-password");
        user.getRoles().add(User.Role.CUSTOMER);
        userRepository.save(user);

        Map<String, Object> addItemBody = new HashMap<>();
        addItemBody.put("productId", product.getId());
        addItemBody.put("quantity", 1);

        mockMvc.perform(post("/api/cart/me/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addItemBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items[0].product.id").value(product.getId()))
                .andExpect(jsonPath("$.items[0].quantity").value(1));

        mockMvc.perform(post("/api/checkout/reserve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").exists());

        Map<String, Object> checkoutBody = new HashMap<>();
        checkoutBody.put("email", "ignored-for-auth@example.com");
        checkoutBody.put("firstName", "Member");
        checkoutBody.put("lastName", "Buyer");
        checkoutBody.put("phone", "+12025550999");
        checkoutBody.put("shippingAddress", Map.of(
                "line1", "456 Oak Ave",
                "line2", "Suite 10",
                "city", "Dallas",
                "region", "TX",
                "postalCode", "75201",
                "country", "US"));
        checkoutBody.put("shippingOptionId", "ship-e2e");
        checkoutBody.put("paymentProvider", "STRIPE");

        MvcResult checkoutResult = mockMvc.perform(post("/api/checkout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkoutBody)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").isNumber())
                .andExpect(jsonPath("$.orderNumber").isString())
                .andExpect(jsonPath("$.orderStatus").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.reservationExpiresAt").exists())
                .andReturn();

        @SuppressWarnings("unchecked")
        Map<String, Object> checkoutResponse = objectMapper.readValue(
                checkoutResult.getResponse().getContentAsString(),
                Map.class);

        Long orderId = ((Number) checkoutResponse.get("orderId")).longValue();
        Order savedOrder = orderRepository.findById(orderId).orElseThrow();
        Payment savedPayment = paymentRepository.findByOrderId(orderId).orElseThrow();

        assertThat(savedOrder.getUser()).isNotNull();
        assertThat(savedOrder.getUser().getEmail()).isEqualTo("member.e2e@example.com");
        assertThat(savedOrder.getEmail()).isEqualTo("member.e2e@example.com");
        assertThat(savedOrder.getGuestToken()).isNull();
        assertThat(savedOrder.getGuestTokenHash()).isNull();
        assertThat(savedOrder.getStatus()).isEqualTo(Order.OrderStatus.PENDING_PAYMENT);
        assertThat(savedOrder.getSubtotal()).isEqualByComparingTo(new BigDecimal("499.99"));
        assertThat(savedOrder.getShippingCost()).isEqualByComparingTo(new BigDecimal("9.99"));
        assertThat(savedOrder.getTotal()).isEqualByComparingTo(new BigDecimal("509.98"));

        assertThat(savedPayment.getStatus()).isEqualTo(Payment.PaymentStatus.PENDING);
        assertThat(savedPayment.getAmount()).isEqualByComparingTo(new BigDecimal("509.98"));
        assertThat(savedPayment.getCurrency()).isEqualTo("USD");

        User updatedUser = userRepository.findByEmail("member.e2e@example.com").orElseThrow();
        assertThat(updatedUser.getPhone()).isEqualTo("+12025550999");
    }
}
