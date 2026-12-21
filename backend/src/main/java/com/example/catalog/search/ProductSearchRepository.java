package com.example.catalog.search;

import com.example.catalog.product.Product;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/**
 * Explicit Mongo queries for search. Filtering, sorting and pagination all happen in MongoDB;
 * only one page of documents (with only the public fields) is ever loaded into the JVM.
 */
@Repository
public class ProductSearchRepository {

    static final Sort SORT = Sort.by(Sort.Order.asc("nameKey"), Sort.Order.asc("_id"));

    private final MongoTemplate mongo;

    public ProductSearchRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public List<ProductSummary> findPage(SearchCriteria criteria) {
        Query query = new Query(filter(criteria)).with(SORT).skip(criteria.offset()).limit(criteria.size());
        query.fields().include("name", "category", "priceCents");
        return mongo.find(query, ProductSummary.class, Product.COLLECTION);
    }

    public long count(SearchCriteria criteria) {
        return mongo.count(new Query(filter(criteria)), Product.COLLECTION);
    }

    /** Field order mirrors the compound indexes: active, [category], nameKey. */
    public static Criteria filter(SearchCriteria criteria) {
        Criteria where = Criteria.where("active").is(true);
        criteria.category().ifPresent(c -> where.and("category").is(c.name()));
        if (!criteria.prefix().isEmpty()) {
            where.and("nameKey").gte(criteria.prefix()).lt(PrefixRange.upperBound(criteria.prefix()));
        }
        return where;
    }
}
