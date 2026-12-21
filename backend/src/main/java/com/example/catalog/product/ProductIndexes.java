package com.example.catalog.product;

import org.bson.Document;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.CompoundIndexDefinition;
import org.springframework.stereotype.Component;

/**
 * Creates the two indexes that serve every search shape (equality, then sort/range keys):
 * <ul>
 *   <li>{@code {active, nameKey, _id}} for "all categories" searches (prefix range + sort on nameKey, _id)</li>
 *   <li>{@code {active, category, nameKey, _id}} for searches filtered by one category</li>
 * </ul>
 * Both satisfy the filter AND the sort from the index, so Mongo never does an in-memory SORT and
 * skip/limit stop after {@code page * size + size} keys.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ProductIndexes implements ApplicationRunner {

    public static final String ACTIVE_NAME = "active_nameKey_id";
    public static final String ACTIVE_CATEGORY_NAME = "active_category_nameKey_id";

    private final MongoTemplate mongo;

    public ProductIndexes(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void run(ApplicationArguments args) {
        ensure();
    }

    public void ensure() {
        var ops = mongo.indexOps(Product.COLLECTION);
        ops.ensureIndex(new CompoundIndexDefinition(
                new Document("active", 1).append("nameKey", 1).append("_id", 1)).named(ACTIVE_NAME));
        ops.ensureIndex(new CompoundIndexDefinition(
                new Document("active", 1).append("category", 1).append("nameKey", 1).append("_id", 1))
                .named(ACTIVE_CATEGORY_NAME));
    }
}
