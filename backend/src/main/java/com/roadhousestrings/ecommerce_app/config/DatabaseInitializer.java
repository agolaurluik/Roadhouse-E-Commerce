package com.roadhousestrings.ecommerce_app.config;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.roadhousestrings.ecommerce_app.modules.brand.Brand;
import com.roadhousestrings.ecommerce_app.modules.brand.BrandRepository;
import com.roadhousestrings.ecommerce_app.modules.category.Category;
import com.roadhousestrings.ecommerce_app.modules.category.CategoryRepository;
import com.roadhousestrings.ecommerce_app.modules.order.DeliveryOption;
import com.roadhousestrings.ecommerce_app.modules.order.DeliveryOptionRepository;
import com.roadhousestrings.ecommerce_app.modules.product.Product;
import com.roadhousestrings.ecommerce_app.modules.product.ProductRepository;
import com.roadhousestrings.ecommerce_app.modules.productReview.ProductReview;
import com.roadhousestrings.ecommerce_app.modules.productReview.ProductReviewRepository;
import com.roadhousestrings.ecommerce_app.modules.user.User;
import com.roadhousestrings.ecommerce_app.modules.user.UserRepository;
import com.roadhousestrings.ecommerce_app.shared.storage.ImageProcessingService;

@Component
@Profile("!test")
public class DatabaseInitializer {

    private static final int CUSTOMER_TARGET = 120;
    private static final int ACOUSTIC_PRODUCT_COUNT = 120;
    private static final int BASS_PRODUCT_COUNT = 120;
    private static final int CLASSICAL_PRODUCT_COUNT = 120;
    private static final int ELECTRIC_PRODUCT_COUNT = 140;
    private static final int CAPO_PRODUCT_COUNT = 60;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductReviewRepository productReviewRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ImageProcessingService imageProcessingService;

    @Autowired
    private DeliveryOptionRepository deliveryOptionRepository;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void initializeDatabase() {
        try {
            // Always ensure delivery options exist
            seedDeliveryOptions();

            long productCount = productRepository.count();
            System.out.println("=== Database Initializer Check ===");
            System.out.println("Product count: " + productCount);
            
            // Only initialize if database is empty
            if (productCount == 0) {
                System.out.println("Database is empty. Initializing with seed data...");

                // Clean up old processed images from previous runs
                cleanupOldProcessedImages();

                // Create admin user
                createAdminUser();

                // Create customer users
                List<User> customers = createCustomerUsers();

                // Create categories
                List<Category> categories = createCategories();

                // Create brands
                List<Brand> brands = createBrands();

                // Process seed images upfront
                Map<String, String> processedImages = processSeedImages();

                // Create products and collect them
                List<Product> allProducts = new ArrayList<>();
                allProducts.addAll(createGuitars(categories, brands, processedImages));
                allProducts.addAll(createCapos(categories, brands, processedImages));

                // Create reviews for products
                createProductReviews(allProducts, customers);

                System.out.println("✓ Database initialization completed!");
            } else {
                System.out.println("Database already populated with " + productCount + " products. Skipping initialization.");
            }
        } catch (Exception e) {
            System.err.println("ERROR during database initialization: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("Failed to initialize database", e);
        }
    }

    private void seedDeliveryOptions() {
        if (deliveryOptionRepository.count() > 0) {
            System.out.println("Delivery options already exist. Skipping.");
            return;
        }
        System.out.println("Seeding delivery options...");

        DeliveryOption parcelbox = new DeliveryOption(
                "itella-parcelbox",
                "Itella SmartPOST Parcel Locker",
                "2-3 business days",
                new BigDecimal("3.50"),
                "EUR");
        deliveryOptionRepository.save(parcelbox);

        DeliveryOption courier = new DeliveryOption(
                "itella-courier",
                "Itella Courier Delivery",
                "1-2 business days",
                new BigDecimal("5.90"),
                "EUR");
        deliveryOptionRepository.save(courier);

        System.out.println("✓ Delivery options seeded.");
    }

    private Map<String, String> processSeedImages() {
        Map<String, String> imageMap = new HashMap<>();
        String[] seedImages = { "Acoustic.png", "Bass.png", "Classical.png", "Electric.png", "Capo.png" };
        String[] imageNames = { "Acoustic", "Bass", "Classical", "Electric", "Capo" };

        for (int i = 0; i < seedImages.length; i++) {
            try {
                String processedUUID = imageProcessingService.processAndStoreSeededImage(seedImages[i]);
                imageMap.put(imageNames[i], processedUUID);
                System.out.println("Processed seed image: " + imageNames[i] + " -> " + processedUUID);
            } catch (Exception e) {
                System.out.println("⚠ Warning: Could not process seed image: " + seedImages[i] + " - " + e.getMessage());
                // For capos, we can continue without image processing
                // For guitar types, this would be an issue but we'll create a fallback
                if ("Capo".equals(imageNames[i])) {
                    System.out.println("  Capos will use legacy image handling");
                } else {
                    System.out.println("  Using legacy image handling for " + imageNames[i]);
                    imageMap.put(imageNames[i], imageNames[i]); // Fall back to name-based
                }
            }
        }

        return imageMap;
    }

    private void cleanupOldProcessedImages() {
        try {
            Path uploadsDir = imageProcessingService.getUploadPath();
            if (!Files.exists(uploadsDir)) {
                System.out.println("Uploads directory does not exist. Skipping cleanup.");
                return;
            }

            System.out.println("Cleaning up old processed images...");
            
            // Find all processed image files (with _thumb, _medium, _large suffixes)
            try (Stream<Path> files = Files.list(uploadsDir)) {
                long deletedCount = files
                    .filter(Files::isRegularFile)
                    .filter(path -> {
                        String filename = path.getFileName().toString();
                        // Delete files that end with _thumb.png, _medium.png, or _large.png
                        return filename.endsWith("_thumb.png") || 
                               filename.endsWith("_medium.png") || 
                               filename.endsWith("_large.png");
                    })
                    .peek(path -> {
                        try {
                            Files.delete(path);
                            System.out.println("Deleted: " + path.getFileName());
                        } catch (IOException e) {
                            System.err.println("Failed to delete: " + path.getFileName() + " - " + e.getMessage());
                        }
                    })
                    .count();
                
                System.out.println("✓ Cleanup completed. Deleted " + deletedCount + " processed image files.");
            }
        } catch (IOException e) {
            System.err.println("⚠ Warning: Could not cleanup old images: " + e.getMessage());
        }
    }

    private void createAdminUser() {
        // Check if admin user already exists
        if (userRepository.findByEmail("admin@example.com").isEmpty()) {
            User admin = new User();
            admin.setFirstName("Admin");
            admin.setLastName("User");
            admin.setEmail("admin@example.com");
            admin.setPasswordHash(passwordEncoder.encode("12345678"));
            admin.setPhone("+1-555-0000");

            Set<User.Role> roles = new HashSet<>();
            roles.add(User.Role.SUPER_ADMIN);
            admin.setRoles(roles);

            userRepository.save(admin);
            System.out.println("Super admin user created: admin@example.com");
        }
    }

    private List<User> createCustomerUsers() {
        List<User> customers = new ArrayList<>();
        String[] estonianFirstNames = {
                "Jaan", "Liis", "Maarja", "Kristjan", "Kadri", "Tarmo", "Anu", "Rasmus", "Kertu", "Priit",
                "Egle", "Marten", "Merle", "Taavi", "Grete", "Rain", "Helin", "Siim", "Reet", "Andrus"
        };
        String[] estonianLastNames = {
                "Kask", "Tamm", "Saar", "Mets", "Pold", "Lepp", "Oja", "Kuusk", "Kivisild", "Kallas",
                "Rebane", "Aas", "Lepik", "Sild", "Toom", "Vaher", "Koppel", "Nurm", "Karu", "Randla"
        };
        String[] internationalFirstNames = {
                "Michael", "Sarah", "Daniel", "Emma", "Lucas", "Olivia", "Noah", "Chloe", "Mateo", "Ava",
                "Ethan", "Hannah", "Leo", "Mia", "Owen", "Sofia", "Liam", "Grace", "Ryan", "Nora"
        };
        String[] internationalLastNames = {
                "Smith", "Johnson", "Williams", "Brown", "Miller", "Wilson", "Taylor", "Anderson", "Thomas",
                "Jackson", "Harris", "Martin", "Young", "King", "Wright", "Hill", "Scott", "Green", "Baker",
                "Adams"
        };

        int createdCount = 0;

        for (int i = 0; i < CUSTOMER_TARGET; i++) {
            boolean useEstonianName = i % 5 < 2;

            String firstName = useEstonianName
                    ? estonianFirstNames[i % estonianFirstNames.length]
                    : internationalFirstNames[i % internationalFirstNames.length];
            String lastName = useEstonianName
                    ? estonianLastNames[(i * 3 + 2) % estonianLastNames.length]
                    : internationalLastNames[(i * 2 + 1) % internationalLastNames.length];

            String email = String.format(
                    "%s.%s%02d@example.com",
                    toEmailToken(firstName),
                    toEmailToken(lastName),
                    i + 1);
            String phone = generatePhoneNumber(useEstonianName, i);

            User customer = userRepository.findByEmail(email).orElse(null);
            if (customer == null) {
                customer = new User();
                customer.setFirstName(firstName);
                customer.setLastName(lastName);
                customer.setEmail(email);
                customer.setPasswordHash(passwordEncoder.encode("12345678"));
                customer.setPhone(phone);

                Set<User.Role> roles = new HashSet<>();
                roles.add(User.Role.CUSTOMER);
                customer.setRoles(roles);

                customer = userRepository.save(customer);
                createdCount++;
            } else {
                boolean changed = false;
                if (customer.getPhone() == null || customer.getPhone().isBlank()) {
                    customer.setPhone(phone);
                    changed = true;
                }
                if (!customer.getRoles().contains(User.Role.CUSTOMER)) {
                    customer.getRoles().add(User.Role.CUSTOMER);
                    changed = true;
                }
                if (changed) {
                    customer = userRepository.save(customer);
                }
            }

            customers.add(customer);
        }

        System.out.println("Customer users ensured: " + customers.size() + " (created " + createdCount + ")");
        return customers;
    }

    private List<Category> createCategories() {
        List<Category> categories = new ArrayList<>();

        String[] categoryNames = { "Acoustic", "Bass", "Classical", "Electric", "Capos" };

        for (String name : categoryNames) {
            Category category = new Category();
            category.setName(name);
            category.setActive(true);
            categories.add(categoryRepository.save(category));
        }

        System.out.println("Categories created: " + categories.size());
        return categories;
    }

    private List<Brand> createBrands() {
        List<Brand> brands = new ArrayList<>();

        String[] brandNames = { "Fender", "Gibson", "Yamaha", "Ibanez", "Martin", "Epiphone", "Cort", "Squier",
                "Jackson", "ESP" };

        for (String name : brandNames) {
            Brand brand = new Brand();
            brand.setName(name);
            brand.setActive(true);
            brands.add(brandRepository.save(brand));
        }

        System.out.println("Brands created: " + brands.size());
        return brands;
    }

    private List<Product> createGuitars(List<Category> categories, List<Brand> brands, Map<String, String> processedImages) {
        List<Product> guitars = new ArrayList<>();

        String acousticUUID = processedImages.getOrDefault("Acoustic", "Acoustic");
        String bassUUID = processedImages.getOrDefault("Bass", "Bass");
        String classicalUUID = processedImages.getOrDefault("Classical", "Classical");
        String electricUUID = processedImages.getOrDefault("Electric", "Electric");

        guitars.addAll(createGuitarSeries(
                "Acoustic",
            ACOUSTIC_PRODUCT_COUNT,
                categories.get(0),
                brands,
                acousticUUID,
                new BigDecimal("289.99")));
        guitars.addAll(createGuitarSeries(
                "Bass",
            BASS_PRODUCT_COUNT,
                categories.get(1),
                brands,
                bassUUID,
                new BigDecimal("399.99")));
        guitars.addAll(createGuitarSeries(
                "Classical",
            CLASSICAL_PRODUCT_COUNT,
                categories.get(2),
                brands,
                classicalUUID,
                new BigDecimal("319.99")));
        guitars.addAll(createGuitarSeries(
                "Electric",
            ELECTRIC_PRODUCT_COUNT,
                categories.get(3),
                brands,
                electricUUID,
                new BigDecimal("449.99")));

        productRepository.saveAll(guitars);
        System.out.println("Guitars created: " + guitars.size());
        return guitars;
    }

    private List<Product> createGuitarSeries(
            String type,
            int count,
            Category category,
            List<Brand> brands,
            String imageBaseFilename,
            BigDecimal basePrice) {
        List<Product> series = new ArrayList<>();

        String[] colors = {
                "Natural", "Black", "Sunburst", "Arctic White", "Candy Apple Red",
                "Midnight Blue", "Walnut Brown", "Emerald Green", "Vintage Amber", "Silver Mist"
        };

        String[] bodyStyles;
        String[] tonewoods;
        String[] pickupConfigs;
        String[] finishes;
        String[] modelFamilies;
        String neckWood;
        String fretboard;
        String bridge;
        String scaleLength;
        String dimensions;
        BigDecimal weight;
        int frets;
        int defaultStringCount;

        switch (type) {
            case "Acoustic" -> {
                bodyStyles = new String[] { "Dreadnought", "Grand Auditorium", "Concert", "Parlor" };
                tonewoods = new String[] { "Solid Spruce Top", "Solid Cedar Top", "Spruce and Mahogany", "Sitka Spruce Top" };
                pickupConfigs = new String[] { "Piezo Preamp", "Passive Acoustic", "Piezo with 3-Band EQ" };
                finishes = new String[] { "Gloss", "Satin", "Open Pore" };
                modelFamilies = new String[] { "Aurora", "Sonata", "Roadhouse", "Heritage", "Studio" };
                neckWood = "Mahogany";
                fretboard = "Rosewood";
                bridge = "Rosewood Bridge";
                scaleLength = "25.5 inches";
                dimensions = "104x40x12 cm";
                weight = new BigDecimal("2.4");
                frets = 20;
                defaultStringCount = 6;
            }
            case "Bass" -> {
                bodyStyles = new String[] { "Precision", "Jazz", "Modern", "PJ" };
                tonewoods = new String[] { "Alder Body", "Ash Body", "Mahogany Body" };
                pickupConfigs = new String[] { "Split Coil", "PJ Pickup Set", "Dual Soapbar" };
                finishes = new String[] { "Gloss", "Satin" };
                modelFamilies = new String[] { "Pulse", "Groove", "Lowline", "Rift", "Atlas" };
                neckWood = "Maple";
                fretboard = "Rosewood";
                bridge = "High-Mass Bass Bridge";
                scaleLength = "34 inches";
                dimensions = "118x36x8 cm";
                weight = new BigDecimal("4.2");
                frets = 21;
                defaultStringCount = 4;
            }
            case "Classical" -> {
                bodyStyles = new String[] { "Concert", "Flamenco", "Cutaway", "Traditional" };
                tonewoods = new String[] { "Solid Cedar Top", "Solid Spruce Top", "Cedar and Rosewood" };
                pickupConfigs = new String[] { "Nylon Acoustic", "Nylon with Piezo" };
                finishes = new String[] { "Natural Matte", "Gloss", "Satin" };
                modelFamilies = new String[] { "Natura", "Segovia", "Luna", "Palma", "Aria" };
                neckWood = "Spanish Cedar";
                fretboard = "Ebony";
                bridge = "Classical Tie Block";
                scaleLength = "25.6 inches";
                dimensions = "102x38x11 cm";
                weight = new BigDecimal("2.1");
                frets = 19;
                defaultStringCount = 6;
            }
            case "Electric" -> {
                bodyStyles = new String[] { "Strat", "Tele", "Single Cut", "Superstrat", "Offset" };
                tonewoods = new String[] { "Alder Body", "Mahogany Body", "Basswood Body" };
                pickupConfigs = new String[] { "SSS", "HSS", "HH", "P90/P90" };
                finishes = new String[] { "Gloss", "Satin", "Metallic Gloss" };
                modelFamilies = new String[] { "Volt", "Riot", "Nova", "Apex", "Velocity" };
                neckWood = "Maple";
                fretboard = "Rosewood";
                bridge = "2-Point Tremolo";
                scaleLength = "25.5 inches";
                dimensions = "100x34x6 cm";
                weight = new BigDecimal("3.5");
                frets = 22;
                defaultStringCount = 6;
            }
            default -> throw new IllegalArgumentException("Unsupported guitar type: " + type);
        }

        String modelPrefix = type.substring(0, 1).toUpperCase(Locale.ROOT);
        String scaleToken = scaleLength.replace(" inches", "''");

        for (int i = 0; i < count; i++) {
            Brand brand = brands.get(i % brands.size());
            String color = colors[(i + type.length()) % colors.length];
            String bodyStyle = bodyStyles[(i * 2 + 1) % bodyStyles.length];
            String tonewood = tonewoods[(i * 3 + 2) % tonewoods.length];
            String pickupConfig = pickupConfigs[(i + 3) % pickupConfigs.length];
            String finish = finishes[(i + 1) % finishes.length];
            String modelFamily = modelFamilies[(i + 2) % modelFamilies.length];
            String modelCode = modelPrefix + String.format("%03d", 300 + i);

            int stringCount = "Electric".equals(type) && i % 8 == 0 ? 7 : defaultStringCount;

            String name = String.format(
                    "%s %s %s, %s, %s, %s, %d-String",
                    brand.getName(),
                    modelFamily,
                    modelCode,
                    color,
                    bodyStyle,
                    scaleToken,
                    stringCount);
            String description = String.format(
                    "%s %s guitar in %s finish with %s and %s construction.",
                    bodyStyle,
                    type.toLowerCase(Locale.ROOT),
                    color.toLowerCase(Locale.ROOT),
                    pickupConfig.toLowerCase(Locale.ROOT),
                    tonewood.toLowerCase(Locale.ROOT));

            BigDecimal price = basePrice.add(new BigDecimal((i % 10) * 17 + (i / 10) * 29));
            BigDecimal salePrice = i % 6 == 0
                    ? price.multiply(new BigDecimal("0.90")).setScale(2, RoundingMode.HALF_UP)
                    : null;
            int stockQuantity = 9 + (i * 3 % 23);

            Product guitar = new Product();
            guitar.setName(name);
            guitar.setDescription(description);
            guitar.setPrice(price);
            guitar.setSalePrice(salePrice);
            guitar.setStockQuantity(stockQuantity);
            guitar.setImageBaseFilename(imageBaseFilename);
            guitar.setImageUrl("/uploads/" + imageBaseFilename + "_large.png");
            guitar.setWeight(weight);
            guitar.setDimensions(dimensions);
            guitar.setSpecs(buildGuitarSpecs(
                    type,
                    color,
                    bodyStyle,
                    tonewood,
                    neckWood,
                    fretboard,
                    pickupConfig,
                    frets,
                    bridge,
                    scaleLength,
                    stringCount,
                    finish));
            guitar.setCategory(category);
            guitar.setBrand(brand);
            guitar.setAverageRating(0.0);
            guitar.setRatingCount(0);

            series.add(guitar);
        }

        return series;
    }

    private List<Product> createCapos(List<Category> categories, List<Brand> brands, Map<String, String> processedImages) {
        List<Product> capos = new ArrayList<>();

        String[] capoFamilies = { "Quick-Change", "Studio Grip", "Performance Clamp", "Pro Trigger", "Tour Lock" };
        String[] capoColors = { "Black", "Silver", "Gold", "Ruby Red", "Midnight Blue", "Graphite" };
        String[] capoMaterials = { "Aluminum Alloy", "Zinc Alloy", "Carbon Composite" };
        String[] springTensions = { "Balanced Tension", "Soft Tension", "High Tension" };
        String[] compatibilities = { "6-String Acoustic", "6-String Electric", "12-String Acoustic" };

        String capoUUID = processedImages.getOrDefault("Capo", "Capo");

        for (int i = 0; i < CAPO_PRODUCT_COUNT; i++) {
            Brand brand = brands.get(i % brands.size());
            String family = capoFamilies[i % capoFamilies.length];
            String color = capoColors[(i + 2) % capoColors.length];
            String material = capoMaterials[(i + 1) % capoMaterials.length];
            String springTension = springTensions[(i + 1) % springTensions.length];
            String compatibility = compatibilities[i % compatibilities.length];

            String name = String.format(
                "%s %s C%02d, %s, %s, %s",
                brand.getName(),
                family,
                i + 1,
                color,
                material,
                compatibility);
            String description = String.format(
                "Trigger-style capo with %s and %s for %s players.",
                springTension.toLowerCase(Locale.ROOT),
                material.toLowerCase(Locale.ROOT),
                compatibility.toLowerCase(Locale.ROOT));

            BigDecimal price = new BigDecimal("19.99").add(new BigDecimal((i % 5) * 2 + (i / 5)));
            BigDecimal salePrice = i % 7 == 0
                ? price.multiply(new BigDecimal("0.85")).setScale(2, RoundingMode.HALF_UP)
                : null;

            Product capo = new Product();
            capo.setName(name);
            capo.setDescription(description);
            capo.setPrice(price);
            capo.setSalePrice(salePrice);
            capo.setStockQuantity(18 + (i * 2 % 27));
            capo.setImageBaseFilename(capoUUID);
            capo.setImageUrl("/uploads/" + capoUUID + "_large.png");
            capo.setWeight(new BigDecimal("0.09"));
            capo.setDimensions("9x4x1.5 cm");
            capo.setSpecs(buildCapoSpecs(color, material, springTension, compatibility));
            capo.setCategory(categories.get(4)); // Capos category
            capo.setBrand(brand);
            capo.setAverageRating(0.0);
            capo.setRatingCount(0);

            capos.add(capo);
        }

        productRepository.saveAll(capos);
        System.out.println("Capos created: " + capos.size());
        return capos;
    }

    private String buildGuitarSpecs(
            String type,
            String color,
            String bodyStyle,
            String tonewood,
            String neck,
            String fretboard,
            String pickups,
            int frets,
            String bridge,
            String scaleLength,
            int stringCount,
            String finish) {
        return String.format(
                "{\"type\":\"%s\",\"color\":\"%s\",\"bodyStyle\":\"%s\",\"tonewood\":\"%s\",\"neck\":\"%s\",\"fretboard\":\"%s\",\"pickups\":\"%s\",\"frets\":%d,\"bridge\":\"%s\",\"scaleLength\":\"%s\",\"strings\":%d,\"finish\":\"%s\"}",
                escapeJson(type),
                escapeJson(color),
                escapeJson(bodyStyle),
                escapeJson(tonewood),
                escapeJson(neck),
                escapeJson(fretboard),
                escapeJson(pickups),
                frets,
                escapeJson(bridge),
                escapeJson(scaleLength),
                stringCount,
                escapeJson(finish));
    }

    private void createProductReviews(List<Product> allProducts, List<User> customers) {
        if (customers.isEmpty() || allProducts.isEmpty()) {
            return;
        }

        List<ProductReview> reviews = new ArrayList<>();
        Map<Long, Integer> ratingTotals = new HashMap<>();
        Map<Long, Integer> ratingCounts = new HashMap<>();
        Set<String> reviewPairs = new HashSet<>();

        int[] ratings = { 3, 4, 5, 4, 5, 3, 4, 5, 5, 4 };
        String[] comments = {
                "Great tone and very comfortable to play.",
                "Build quality is solid and tuning is stable.",
                "Excellent value for this price range.",
                "Finish looks even better in person.",
                "Good setup out of the box, needed only minor adjustment.",
                "Fast neck and clear articulation across strings.",
                "Very reliable for rehearsals and weekly gigs.",
                "Warm sound with plenty of sustain.",
                "The hardware feels premium and durable.",
                "Exactly what I needed for my style of playing."
        };

        // Ensure every product has at least one review.
        for (int i = 0; i < allProducts.size(); i++) {
            Product product = allProducts.get(i);
            User user = customers.get(i % customers.size());
            int rating = ratings[i % ratings.length];
            String comment = comments[i % comments.length];
            addReview(reviews, ratingTotals, ratingCounts, reviewPairs, product, user, rating, comment);
        }

        // Ensure every customer has multiple prior rating activities.
        for (int userIndex = 0; userIndex < customers.size(); userIndex++) {
            User user = customers.get(userIndex);
            int additionalReviews = 5 + (userIndex % 4);

            for (int offset = 0; offset < additionalReviews; offset++) {
                int productIndex = Math.floorMod(userIndex * 13 + offset * 17 + 5, allProducts.size());
                int attempts = 0;

                while (attempts < allProducts.size()) {
                    Product product = allProducts.get(productIndex);
                    String pairKey = buildReviewPairKey(product, user);

                    if (!reviewPairs.contains(pairKey)) {
                        int rating = ratings[(userIndex + offset + 2) % ratings.length];
                        String comment = comments[(userIndex + offset + 3) % comments.length];
                        addReview(reviews, ratingTotals, ratingCounts, reviewPairs, product, user, rating, comment);
                        break;
                    }

                    productIndex = (productIndex + 1) % allProducts.size();
                    attempts++;
                }
            }
        }

        for (Product product : allProducts) {
            Long productId = product.getId();
            int count = ratingCounts.getOrDefault(productId, 0);

            if (count == 0) {
                product.setRatingCount(0);
                product.setAverageRating(0.0);
                continue;
            }

            int total = ratingTotals.get(productId);
            product.setRatingCount(count);
            product.setAverageRating((double) total / count);
        }

        productRepository.saveAll(allProducts);
        productReviewRepository.saveAll(reviews);
        System.out.println("Product reviews created: " + reviews.size());
    }

    private void addReview(
            List<ProductReview> reviews,
            Map<Long, Integer> ratingTotals,
            Map<Long, Integer> ratingCounts,
            Set<String> reviewPairs,
            Product product,
            User user,
            int rating,
            String comment) {
        String pairKey = buildReviewPairKey(product, user);
        if (reviewPairs.contains(pairKey)) {
            return;
        }

        ProductReview review = new ProductReview();
        review.setProduct(product);
        review.setUser(user);
        review.setRating(rating);
        review.setComment(comment);
        reviews.add(review);
        reviewPairs.add(pairKey);

        Long productId = product.getId();
        ratingTotals.put(productId, ratingTotals.getOrDefault(productId, 0) + rating);
        ratingCounts.put(productId, ratingCounts.getOrDefault(productId, 0) + 1);
    }

    private String buildReviewPairKey(Product product, User user) {
        return product.getId() + ":" + user.getId();
    }

    private String buildCapoSpecs(String color, String material, String springTension, String compatibility) {
        return String.format(
                "{\"type\":\"Capo\",\"color\":\"%s\",\"material\":\"%s\",\"compatibility\":\"%s\",\"capoStyle\":\"Trigger\",\"springTension\":\"%s\",\"padType\":\"Silicone Rubber\",\"quickRelease\":true}",
                escapeJson(color),
                escapeJson(material),
                escapeJson(compatibility),
                escapeJson(springTension));
    }

    private String escapeJson(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }

    private String toEmailToken(String value) {
        return value
                .toLowerCase(Locale.ROOT)
                .replace("'", "")
                .replace("-", "")
                .replace(" ", "")
                .replaceAll("[^a-z0-9]", "");
    }

    private String generatePhoneNumber(boolean estonian, int index) {
        if (estonian) {
            return String.format(
                    "+372 5%03d%03d",
                    100 + (index * 37) % 900,
                    100 + (index * 53) % 900);
        }

        String[] countryCodes = { "+1", "+44", "+49", "+46", "+358" };
        String countryCode = countryCodes[index % countryCodes.length];
        return String.format(
                "%s-%03d-%03d-%04d",
                countryCode,
                200 + (index * 11) % 700,
                100 + (index * 17) % 900,
                1000 + (index * 83) % 9000);
    }
}

