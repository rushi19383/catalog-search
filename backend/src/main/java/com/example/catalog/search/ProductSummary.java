package com.example.catalog.search;

import com.example.catalog.product.Category;

/** Public projection of a product: no nameKey, no active flag. */
public record ProductSummary(String id, String name, Category category, int priceCents) {
}
