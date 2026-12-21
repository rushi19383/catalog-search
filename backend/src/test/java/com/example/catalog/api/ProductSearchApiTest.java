package com.example.catalog.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.catalog.product.Product;
import com.example.catalog.product.ProductIndexes;
import com.example.catalog.search.ProductSearchRepository;
import com.example.catalog.search.SearchCriteria;
import com.example.catalog.seed.CatalogSeeder;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import com.example.catalog.product.Category;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end through the real Spring MVC stack against a real MongoDB (Testcontainers).
 * Each test starts from the 7 spec fixtures plus a little noise data.
 */
@SpringBootTest(properties = "catalog.seed.enabled=false")
@AutoConfigureMockMvc
@Testcontainers
class ProductSearchApiTest {

    @Container
    @ServiceConnection
    static MongoDBContainer mongo = new MongoDBContainer("mongo:7");

    @Autowired
    MockMvc mvc;

    @Autowired
    MongoTemplate template;

    @Autowired
    ProductIndexes indexes;

    @BeforeEach
    void resetData() {
        template.dropCollection(Product.COLLECTION);
        indexes.ensure();
        List<Product> rows = new ArrayList<>(CatalogSeeder.fixtures());
        for (int i = 1; i <= 200; i++) {
            rows.add(new Product("GEN-%05d".formatted(i), "Item %05d".formatted(i), "item %05d".formatted(i),
                    Category.TOOLS, 100 * i, i % 10 != 0));
        }
        template.insert(rows, Product.COLLECTION);
    }

    private ResultActions search(String... params) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/products/search");
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request);
    }

    @Test
    void a3_trimmedUppercasePrefixReturnsActiveToolsInDeterministicOrder() throws Exception {
        search("q", " ALPHA ", "category", "TOOLS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-001", "FIX-002", "FIX-003")))
                .andExpect(jsonPath("$.total").value(3));
    }

    @Test
    void responseExposesPublicFieldsOnly() throws Exception {
        search("q", "alpha drill", "size", "1")
                .andExpect(jsonPath("$.items[0].id").value("FIX-001"))
                .andExpect(jsonPath("$.items[0].name").value("Alpha Drill"))
                .andExpect(jsonPath("$.items[0].category").value("TOOLS"))
                .andExpect(jsonPath("$.items[0].priceCents").value(10000))
                .andExpect(jsonPath("$.items[0].nameKey").doesNotExist())
                .andExpect(jsonPath("$.items[0].active").doesNotExist());
    }

    @Test
    void a4_regexCharactersAreMatchedLiterally() throws Exception {
        search("q", "A+B")
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-005")))
                .andExpect(jsonPath("$.total").value(1));
        search("q", ".*")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").value(empty()))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void a5_categoryFilterAndInvalidCategory() throws Exception {
        search("q", "alpha", "category", "OFFICE")
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-007")));
        search("category", "TO")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.parameter").value("category"));
    }

    @Test
    void a6_paginationKeepsTotalAndReturnsEmptyPastTheEnd() throws Exception {
        search("q", "alpha", "category", "TOOLS", "size", "2", "page", "0")
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-001", "FIX-002")))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        search("q", "alpha", "category", "TOOLS", "size", "2", "page", "1")
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-003")));
        search("q", "alpha", "category", "TOOLS", "size", "2", "page", "2")
                .andExpect(jsonPath("$.items").value(empty()))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void a7_invalidParametersReturn400NotServerError() throws Exception {
        String[][] invalid = {
                {"page", "-1"}, {"page", "1001"}, {"size", "0"}, {"size", "101"},
                {"size", "abc"}, {"q", "x".repeat(81)}
        };
        for (String[] p : invalid) {
            search(p[0], p[1])
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString(p[0])));
        }
        search("q", "no such product")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void blankQueryMatchesAllActiveProductsOnly() throws Exception {
        // 6 active fixtures + 180 active generated rows (every 10th of 200 is inactive)
        search("size", "100")
                .andExpect(jsonPath("$.total").value(186))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].id").value("FIX-005")); // "a+b adapter" sorts first
    }

    @Test
    void a8_broadSearchIsServedByAnIndexWithoutInMemorySort() {
        Document plan = explain(SearchCriteria.parse("", null, "0", "20"));
        String winning = plan.toJson();

        assertThat(winning).contains("IXSCAN").contains(ProductIndexes.ACTIVE_NAME)
                .doesNotContain("COLLSCAN").doesNotContain("\"stage\": \"SORT\"");

        Document categoryPlan = explain(SearchCriteria.parse("item", "TOOLS", "0", "20"));
        assertThat(categoryPlan.toJson()).contains("IXSCAN").contains(ProductIndexes.ACTIVE_CATEGORY_NAME)
                .doesNotContain("COLLSCAN").doesNotContain("\"stage\": \"SORT\"");
    }

    /** Runs the same find the repository issues, through the explain command. */
    private Document explain(SearchCriteria criteria) {
        Document find = new Document("find", Product.COLLECTION)
                .append("filter", new Query(ProductSearchRepository.filter(criteria)).getQueryObject())
                .append("sort", new Document("nameKey", 1).append("_id", 1))
                .append("skip", (int) criteria.offset())
                .append("limit", criteria.size());
        Document result = template.getDb().runCommand(
                new Document("explain", find).append("verbosity", "queryPlanner"));
        return result.get("queryPlanner", Document.class).get("winningPlan", Document.class);
    }
}
