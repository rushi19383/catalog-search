package com.example.catalog.api;

import com.example.catalog.search.ProductSearchService;
import com.example.catalog.search.SearchCriteria;
import com.example.catalog.search.SearchPage;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductSearchController {

    private final ProductSearchService service;

    public ProductSearchController(ProductSearchService service) {
        this.service = service;
    }

    /**
     * Parameters are bound as raw strings so that every validation failure (including a
     * non-numeric size) goes through {@link SearchCriteria#parse} and yields the same 400 body.
     */
    @GetMapping("/search")
    public SearchPage search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        return service.search(SearchCriteria.parse(q, category, page, size));
    }
}
