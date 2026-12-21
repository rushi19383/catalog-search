package com.example.catalog.seed;

import com.example.catalog.product.Category;
import com.example.catalog.product.Product;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * Deterministic seed: 50,000 generated "Item NNNNN" rows plus the 7 spec fixtures (50,007 total).
 * Runs only when the collection is empty, so restarts are cheap and data is never duplicated.
 */
@Component
@ConditionalOnProperty(prefix = "catalog.seed", name = "enabled", havingValue = "true")
public class CatalogSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CatalogSeeder.class);
    private static final int BATCH = 5_000;

    private final MongoTemplate mongo;
    private final SeedProperties properties;

    public CatalogSeeder(MongoTemplate mongo, SeedProperties properties) {
        this.mongo = mongo;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (mongo.estimatedCount(Product.COLLECTION) > 0) {
            log.info("products collection already populated; skipping seed");
            return;
        }
        mongo.insert(fixtures(), Product.COLLECTION);
        List<Product> batch = new ArrayList<>(BATCH);
        for (int i = 1; i <= properties.generatedCount(); i++) {
            batch.add(generated(i));
            if (batch.size() == BATCH) {
                mongo.insert(batch, Product.COLLECTION);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            mongo.insert(batch, Product.COLLECTION);
        }
        log.info("Seeded {} products", mongo.estimatedCount(Product.COLLECTION));
    }

    public static List<Product> fixtures() {
        return List.of(
                product("FIX-001", "Alpha Drill", Category.TOOLS, 10_000, true),
                product("FIX-002", "Alpha Drill", Category.TOOLS, 12_000, true),
                product("FIX-003", "Alpha Driver", Category.TOOLS, 8_500, true),
                product("FIX-004", "Alpha Hidden", Category.TOOLS, 5_000, false),
                product("FIX-005", "A+B Adapter", Category.ELECTRONICS, 1_999, true),
                product("FIX-006", "AB Adapter", Category.ELECTRONICS, 2_499, true),
                product("FIX-007", "Alpha Notebook", Category.OFFICE, 499, true));
    }

    static Product generated(int n) {
        Category[] categories = Category.values();
        // Every 10th generated item is inactive so the active filter is exercised at scale.
        return product("GEN-%05d".formatted(n), "Item %05d".formatted(n),
                categories[n % categories.length], 100 + (n * 37) % 99_900, n % 10 != 0);
    }

    static Product product(String id, String name, Category category, int priceCents, boolean active) {
        return new Product(id, name, name.toLowerCase(Locale.ROOT), category, priceCents, active);
    }
}
