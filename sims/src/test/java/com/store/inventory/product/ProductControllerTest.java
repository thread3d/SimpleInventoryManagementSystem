package com.store.inventory.product;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(username = "admin", roles = "ADMIN")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:inventory-controller-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private String createProduct(String name) throws Exception {
        return mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","description":"A useful gadget","price":24.50,"quantity":7}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getHeader("Location");
    }

    private String path(String location) {
        return URI.create(location).getPath();
    }

    @Test
    void createsProduct() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Gadget","description":"A useful gadget","price":24.50,"quantity":7}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/api/products/\\d+")))
                .andExpect(jsonPath("$.name").value("Gadget"))
                .andExpect(jsonPath("$.quantity").value(7))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists());
    }

    @Test
    void getsProductById() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(get(path(location)))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(jsonPath("$.name").value("Gadget"));
    }

    @Test
    void listsProducts() throws Exception {
        createProduct("Gadget");

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Gadget"));
    }

    @Test
    void paginatesProducts() throws Exception {
        createProduct("Alpha");
        createProduct("Beta");
        createProduct("Gamma");

        mockMvc.perform(get("/api/products")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Alpha"))
                .andExpect(jsonPath("$.content[1].name").value("Beta"));
    }

    @Test
    void updatesProductQuantity() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(patch(path(location))
                        .header(HttpHeaders.IF_MATCH, "\"0\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":42}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Gadget"))
                .andExpect(jsonPath("$.quantity").value(42));
    }

    @Test
    void rejectsStaleIfMatch() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(patch(path(location))
                        .header(HttpHeaders.IF_MATCH, "\"99\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isPreconditionFailed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void rejectsMalformedIfMatch() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(patch(path(location))
                        .header(HttpHeaders.IF_MATCH, "not-a-version")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidSortProperty() throws Exception {
        mockMvc.perform(get("/api/products").param("sort", "doesNotExist"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void rejectsUnsupportedMediaType() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("name=Widget"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void updatesNameAndPrice() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(patch(path(location))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Gadget Pro\",\"price\":12.34}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Gadget Pro"))
                .andExpect(jsonPath("$.price").value(12.34));
    }

    @Test
    void rejectsProductWithBlankName() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"   ","description":"","price":1.00,"quantity":1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("name")));
    }

    @Test
    void rejectsProductWithNegativePrice() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bad","description":"","price":-1.00,"quantity":1}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsProductWithTooManyDecimalPlaces() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bad","description":"","price":1.005,"quantity":1}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsProductWithoutPrice() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bad","description":"","quantity":1}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateName() throws Exception {
        createProduct("Gadget");

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"gadget","description":"","price":1.00,"quantity":1}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("already exists")));
    }

    @Test
    void returns404ForUnknownProduct() throws Exception {
        mockMvc.perform(get("/api/products/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returns400ForMalformedJson() throws Exception {
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void returns400ForNonPositiveId() throws Exception {
        mockMvc.perform(get("/api/products/-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsPutWithProblemDetail() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(put(path(location))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Other\"}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void returns404ForUnknownPath() throws Exception {
        mockMvc.perform(get("/api/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void searchesProductsByName() throws Exception {
        createProduct("Gadget");

        mockMvc.perform(get("/api/products/search").param("name", "gad"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Gadget"));
    }

    @Test
    void searchTreatsPercentAsLiteral() throws Exception {
        createProduct("Gadget");
        createProduct("100% Cotton");

        mockMvc.perform(get("/api/products/search").param("name", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("100% Cotton"));
    }

    @Test
    void deletesProduct() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(delete(path(location)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(path(location)))
                .andExpect(status().isNotFound());
    }

    @Test
    void adjustsStockAndListsMovements() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(post(path(location) + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":5,\"reason\":\"delivery\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(12));

        mockMvc.perform(get(path(location) + "/movements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].delta").value(5))
                .andExpect(jsonPath("$.content[0].type").value("ADJUSTMENT"))
                .andExpect(jsonPath("$.content[0].actor").value("admin"))
                .andExpect(jsonPath("$.content[0].reason").value("delivery"))
                .andExpect(jsonPath("$.content[0].resultingQuantity").value(12));
    }

    @Test
    void idempotentStockAdjustment() throws Exception {
        String location = createProduct("Gadget");
        String body = """
                {"delta":2,"type":"RECEIPT","reason":"delivery","idempotencyKey":"key-1"}
                """;

        mockMvc.perform(post(path(location) + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(9));

        mockMvc.perform(post(path(location) + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(9));

        mockMvc.perform(get(path(location) + "/movements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].type").value("RECEIPT"))
                .andExpect(jsonPath("$.content[0].actor").value("admin"))
                .andExpect(jsonPath("$.content[0].idempotencyKey").value("key-1"));
    }

    @Test
    void rejectsStockAdjustmentBelowZero() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(post(path(location) + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":-8,\"reason\":\"shrink\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(get(path(location) + "/movements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void rejectsZeroStockAdjustment() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(post(path(location) + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":0,\"reason\":\"noop\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returns404ForStockAdjustmentOfUnknownProduct() throws Exception {
        mockMvc.perform(post("/api/products/999999/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":1,\"reason\":\"delivery\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void archivesAndUnarchivesProduct() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(post(path(location) + "/archive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        mockMvc.perform(get(path(location)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(true));

        mockMvc.perform(post(path(location) + "/unarchive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.archived").value(false));

        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void rejectsAdjustingArchivedProduct() throws Exception {
        String location = createProduct("Gadget");
        mockMvc.perform(post(path(location) + "/archive"))
                .andExpect(status().isOk());

        mockMvc.perform(post(path(location) + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":1,\"reason\":\"delivery\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDeletingProductWithStockHistory() throws Exception {
        String location = createProduct("Gadget");

        mockMvc.perform(post(path(location) + "/stock")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delta\":1,\"reason\":\"delivery\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(delete(path(location)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
