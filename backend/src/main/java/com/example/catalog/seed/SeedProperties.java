package com.example.catalog.seed;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "catalog.seed")
public record SeedProperties(boolean enabled, int generatedCount) {
}
