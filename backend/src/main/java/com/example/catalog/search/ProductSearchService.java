package com.example.catalog.search;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ProductSearchService {

    private final ProductSearchRepository repository;

    public ProductSearchService(ProductSearchRepository repository) {
        this.repository = repository;
    }

    public SearchPage search(SearchCriteria criteria) {
        long total = repository.count(criteria);
        // Out-of-range (but valid) pages return no items with the real total; skip the find entirely.
        List<ProductSummary> items = criteria.offset() >= total ? List.of() : repository.findPage(criteria);
        return SearchPage.of(items, criteria, total);
    }
}
