package com.example.catalog.product;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Persistence model for the {@code products} collection. Never returned from the API directly;
 * see {@link com.example.catalog.search.ProductSummary}.
 */
@Document(collection = Product.COLLECTION)
public record Product(
        @Id String id,
        String name,
        String nameKey,
        Category category,
        int priceCents,
        boolean active) {

    public static final String COLLECTION = "products";
}
