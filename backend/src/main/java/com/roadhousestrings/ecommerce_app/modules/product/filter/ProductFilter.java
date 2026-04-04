package com.roadhousestrings.ecommerce_app.modules.product.filter;

import java.math.BigDecimal;
import java.util.List;

public record ProductFilter(
    String name,
    BigDecimal minPrice,
    BigDecimal maxPrice,
    List<Long> brandIds,
    List<Long> categoryIds
) {}
