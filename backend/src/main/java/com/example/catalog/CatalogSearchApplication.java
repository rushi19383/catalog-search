package com.example.catalog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CatalogSearchApplication {

    public static void main(String[] args) {
        SpringApplication.run(CatalogSearchApplication.class, args);
    }
}
