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
    final List<User> created = new ArrayList<>();

    @AfterEach
    void cleanUp() { users.deleteAll(created); }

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
    @Test void adminCanListAllOrders() throws Exception { assertEquals(200, call("GET", "/admin/orders", tokenFor("USER", "ADMIN"))); }
    @Test void unsignedWebhookIsRejected() throws Exception { assertEquals(401, call("POST", "/payments/webhook", null)); }
}
