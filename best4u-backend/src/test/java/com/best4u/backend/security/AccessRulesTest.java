package com.best4u.backend.security;

import com.best4u.backend.user.entity.User;
import com.best4u.backend.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** Who may call what, against the real filter chain and a real Postgres. Runs when TEST_DB_URL is set. */
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL}",
        "spring.datasource.username=postgres",
        "spring.datasource.password=${TEST_DB_PASSWORD}",
        "best4u.jwt.secret=test-only-secret-that-is-at-least-32-bytes",
        "razorpay.key.id=unused", "razorpay.key.secret=unused",
        "best4u.admin.email=admin@example.test", "best4u.admin.password=test-only-password"
})
class AccessRulesTest {
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;
    @Autowired com.best4u.backend.product.repository.ProductRepository products;
    @Autowired com.best4u.backend.category.repository.CategoryRepository categories;
    final List<com.best4u.backend.product.entity.Product> createdProducts = new ArrayList<>();
    final List<com.best4u.backend.category.entity.Category> createdCategories = new ArrayList<>();
    final List<User> created = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        products.deleteAll(createdProducts);
        categories.deleteAll(createdCategories);
        users.deleteAll(created);
    }

    com.best4u.backend.product.entity.Product product(com.best4u.backend.product.entity.ProductStatus status, Long sellerId) {
        var c = new com.best4u.backend.category.entity.Category();
        c.setName("Test " + UUID.randomUUID());
        c.setSlug("test-" + UUID.randomUUID());
        c = categories.save(c);
        createdCategories.add(c);
        var p = new com.best4u.backend.product.entity.Product();
        p.setName("Unlisted thing");
        p.setPrice(new java.math.BigDecimal("10.00"));
        p.setCategoryId(c.getId());
        p.setStockQuantity(5);
        p.setSellerId(sellerId);
        p.setStatus(status);
        p = products.save(p);
        createdProducts.add(p);
        return p;
    }

    User userWith(String... roles) {
        User u = new User();
        u.setFirstName("Test"); u.setLastName("User");
        u.setEmail(UUID.randomUUID() + "@example.test");
        u.setPasswordHash("unused");
        u.setRoles(new ArrayList<>(List.of(roles)));
        u = users.save(u);
        created.add(u);
        return u;
    }

    String tokenFor(String... roles) {
        User u = new User();
        u.setFirstName("Test");
        u.setLastName("User");
        u.setEmail(UUID.randomUUID() + "@example.test");
        u.setPasswordHash("unused");
        u.setRoles(new ArrayList<>(List.of(roles)));
        u = users.save(u);
        created.add(u);
        return jwt.generateToken(u.getId());
    }

    int call(String method, String path, String token) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api" + path))
                .method(method, HttpRequest.BodyPublishers.ofString("{}")).header("Content-Type", "application/json");
        if (token != null) b.header("Authorization", "Bearer " + token);
        return HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    int callBody(String method, String path, String token, String json) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api" + path))
                .method(method, HttpRequest.BodyPublishers.ofString(json)).header("Content-Type", "application/json");
        if (token != null) b.header("Authorization", "Bearer " + token);
        return HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @Test void anonymousCanBrowse() throws Exception { assertEquals(200, call("GET", "/products", null)); }
    @Test void anonymousCannotSeeOrders() throws Exception { assertEquals(401, call("GET", "/orders", null)); }
    @Test void anonymousCannotResendVerification() throws Exception { assertEquals(401, call("POST", "/auth/resend-verification", null)); }
    @Test void userCanSeeOwnOrders() throws Exception { assertEquals(200, call("GET", "/orders", tokenFor("USER"))); }
    @Test void userCannotListAllOrders() throws Exception { assertEquals(403, call("GET", "/admin/orders", tokenFor("USER"))); }
    @Test void sellerCannotRefund() throws Exception { assertEquals(403, call("POST", "/admin/orders/1/refund", tokenFor("USER", "SELLER"))); }
    @Test void userCannotManageCoupons() throws Exception { assertEquals(403, call("GET", "/coupons/mine", tokenFor("USER"))); }
    @Test void userCannotCreateCategory() throws Exception { assertEquals(403, call("POST", "/categories", tokenFor("USER"))); }
    @Test void sellerCannotCreateCategory() throws Exception { assertEquals(403, call("POST", "/categories", tokenFor("USER", "SELLER"))); }
    @Test void adminMayCreateCategory() throws Exception { assertNotEquals(403, call("POST", "/categories", tokenFor("USER", "ADMIN"))); }
    @Test void anonymousCanListCategories() throws Exception { assertEquals(200, call("GET", "/categories", null)); }
    @Test void pendingProductIsHiddenFromTheShopper() throws Exception {
        var p = product(com.best4u.backend.product.entity.ProductStatus.PENDING_REVIEW, 1L);
        assertEquals(404, call("GET", "/products/" + p.getId(), null));
        assertEquals(404, call("GET", "/products/" + p.getId(), tokenFor("USER")));
    }
    @Test void pendingProductIsVisibleToItsSellerAndToAdmins() throws Exception {
        var seller = userWith("USER", "SELLER");
        var p = product(com.best4u.backend.product.entity.ProductStatus.PENDING_REVIEW, seller.getId());
        assertEquals(200, call("GET", "/products/" + p.getId(), jwt.generateToken(seller.getId())));
        assertEquals(200, call("GET", "/products/" + p.getId(), tokenFor("USER", "ADMIN")));
    }
    @Test void approvedProductIsPublic() throws Exception {
        var p = product(com.best4u.backend.product.entity.ProductStatus.APPROVED, 1L);
        assertEquals(200, call("GET", "/products/" + p.getId(), null));
    }
    @Test void unapprovedProductCannotBeAddedToCart() throws Exception {
        var p = product(com.best4u.backend.product.entity.ProductStatus.REJECTED, 1L);
        assertEquals(404, callBody("POST", "/cart/items", tokenFor("USER"), "{\"productId\":" + p.getId() + ",\"quantity\":1}"));
    }
    @Test void cartItemWithoutQuantityIsRejectedCleanly() throws Exception {
        assertEquals(400, callBody("POST", "/cart/items", tokenFor("USER"), "{\"productId\":1}"));
    }
    @Test void tokenOfADeletedUserIsNotAccepted() throws Exception {
        var u = userWith("USER");
        String token = jwt.generateToken(u.getId());
        assertEquals(200, call("GET", "/orders", token));
        users.deleteAll(List.of(u));
        created.remove(u);
        assertEquals(401, call("GET", "/orders", token));
    }
    @Test void addressesRequireLogin() throws Exception { assertEquals(401, call("GET", "/addresses", null)); }
    @Test void userCanListOwnAddresses() throws Exception { assertEquals(200, call("GET", "/addresses", tokenFor("USER"))); }
    @Test void adminCanListAllOrders() throws Exception { assertEquals(200, call("GET", "/admin/orders", tokenFor("USER", "ADMIN"))); }
    @Test void unsignedWebhookIsRejected() throws Exception { assertEquals(401, call("POST", "/payments/webhook", null)); }
}
