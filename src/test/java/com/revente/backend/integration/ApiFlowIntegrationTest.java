package com.revente.backend.integration;

import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;

/**
 * Boots the whole app (demo profile: login code is always 123456) against a real PostgreSQL:
 * Flyway migrations, schema validation, seed data, security and the main API flows.
 * Skipped automatically when Docker is not available.
 */
@SpringBootTest(properties = "jwt.secret=dGVzdC1zZWNyZXQta2V5LXdpdGgtYXQtbGVhc3QtMzItYnl0ZXMhIQ==")
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@Testcontainers(disabledWithoutDocker = true)
class ApiFlowIntegrationTest {

    private static final String COLDPLAY = "33333333-3333-3333-3333-333333333333";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    // ---- helpers ----

    private JsonNode call(MockHttpServletRequestBuilder request) throws Exception {
        return objectMapper.readTree(mockMvc.perform(request).andReturn().getResponse().getContentAsString());
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private JsonNode emailLogin(String email) throws Exception {
        mockMvc.perform(json(post("/api/v1/auth/email/send-code"), "{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());
        return call(json(post("/api/v1/auth/email/login"), "{\"email\":\"" + email + "\",\"code\":\"123456\"}"));
    }

    private String tokenFor(String email) throws Exception {
        return emailLogin(email).at("/data/token").asText();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    // ---- public endpoints ----

    @Test
    void healthDocsAndRoot_arePublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Revente API"));
        mockMvc.perform(post("/api/v1/auth/send-otp")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NOT_FOUND"));
        mockMvc.perform(get("/")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui.html"));
    }

    @Test
    void catalog_isPublic_pagedAndFiltered() throws Exception {
        mockMvc.perform(get("/api/v1/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(greaterThan(3)))
                .andExpect(jsonPath("$.data.page").value(0));
        mockMvc.perform(get("/api/v1/events").param("category", "SPORTS").param("q", "perú"))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].title").value("Perú vs Brasil - Eliminatorias"));
        mockMvc.perform(get("/api/v1/events").param("category", "NOPE")).andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/events/" + COLDPLAY)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Coldplay World Tour"));
        mockMvc.perform(get("/api/v1/events/" + COLDPLAY + "/tickets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].listingPrice").value(350.0))
                .andExpect(jsonPath("$.data.content[0].seller.username").value("juanperez"))
                .andExpect(jsonPath("$.data.content[0].seller.dni").doesNotExist());
    }

    @Test
    void protectedEndpoints_requireToken_andCorsAllowsFrontend() throws Exception {
        mockMvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));

        mockMvc.perform(options("/api/v1/events").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mockMvc.perform(options("/api/v1/events").header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    // ---- auth ----

    @Test
    void emailLogin_wrongCode_thenRightCode_meAndRefresh() throws Exception {
        mockMvc.perform(json(post("/api/v1/auth/email/send-code"), "{\"email\":\"no-es-correo\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(json(post("/api/v1/auth/email/send-code"), "{\"email\":\"Lucia@Mail.com\"}"));
        mockMvc.perform(json(post("/api/v1/auth/email/login"), "{\"email\":\"lucia@mail.com\",\"code\":\"000000\"}"))
                .andExpect(status().isUnauthorized());
        JsonNode login = call(json(post("/api/v1/auth/email/login"),
                "{\"email\":\"lucia@mail.com\",\"code\":\"123456\"}"));
        String token = login.at("/data/token").asText();

        mockMvc.perform(get("/api/v1/users/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("lucia@mail.com"))
                .andExpect(jsonPath("$.data.role").value("USER"));
        mockMvc.perform(post("/api/v1/auth/refresh").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.token").isNotEmpty());
        mockMvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    void googleLogin_withoutClientId_isRejectedCleanly() throws Exception {
        mockMvc.perform(json(post("/api/v1/auth/google"), "{\"idToken\":\"fake\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void twoFactor_fullFlow() throws Exception {
        String token = tokenFor("vendedor@mail.com");

        JsonNode setup = call(post("/api/v1/users/me/2fa/setup").header("Authorization", bearer(token)));
        String secret = setup.at("/data/secret").asText();
        org.assertj.core.api.Assertions.assertThat(setup.at("/data/qrImage").asText()).startsWith("data:image/png");

        JsonNode enabled = call(json(post("/api/v1/users/me/2fa/enable").header("Authorization", bearer(token)),
                "{\"code\":\"" + code(secret) + "\"}"));
        org.assertj.core.api.Assertions.assertThat(enabled.at("/data/recoveryCodes").size()).isEqualTo(8);

        JsonNode step1 = emailLogin("vendedor@mail.com");
        org.assertj.core.api.Assertions.assertThat(step1.at("/data/twoFactorRequired").asBoolean()).isTrue();
        org.assertj.core.api.Assertions.assertThat(step1.at("/data/token").isMissingNode()).isTrue();
        String challenge = step1.at("/data/challengeId").asText();

        mockMvc.perform(json(post("/api/v1/auth/2fa/verify"),
                        "{\"challengeId\":\"" + challenge + "\",\"code\":\"" + code(secret) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.twoFactorEnabled").value(true));
    }

    // ---- admin & tickets ----

    @Test
    void onlyAdmin_canCreateAndCancelEvents() throws Exception {
        String event = "{\"title\":\"Show nuevo\",\"location\":\"Lima\",\"eventDate\":\"2030-05-01T20:00:00\","
                + "\"category\":\"CONCERT\"}";
        mockMvc.perform(json(post("/api/v1/events").header("Authorization", bearer(tokenFor("user@mail.com"))), event))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));

        String admin = tokenFor("admin@revente.com");
        mockMvc.perform(json(post("/api/v1/events").header("Authorization", bearer(admin)), "{\"title\":\"x\"}"))
                .andExpect(status().isBadRequest());
        String id = call(json(post("/api/v1/events").header("Authorization", bearer(admin)), event))
                .at("/data/id").asText();
        mockMvc.perform(json(patch("/api/v1/events/" + id).header("Authorization", bearer(admin)),
                        "{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    void seller_publishesPausesAndWithdraws_otherUsersCannot() throws Exception {
        String seller = tokenFor("seller2@mail.com");
        mockMvc.perform(json(patch("/api/v1/users/profile").header("Authorization", bearer(seller)),
                "{\"username\":\"seller2\"}")).andExpect(status().isOk());

        JsonNode created = call(json(post("/api/v1/tickets").header("Authorization", bearer(seller)),
                "{\"eventId\":\"" + COLDPLAY + "\",\"section\":\"Platea\",\"rowSeat\":\"F3\","
                        + "\"originalPrice\":300,\"listingPrice\":280,\"quantity\":1}"));
        String ticketId = created.at("/data/id").asText();
        org.assertj.core.api.Assertions.assertThat(created.at("/data/seller/passwordHash").isMissingNode()).isTrue();

        mockMvc.perform(get("/api/v1/tickets/mine").header("Authorization", bearer(seller)))
                .andExpect(jsonPath("$.data[0].id").value(ticketId));

        mockMvc.perform(delete("/api/v1/tickets/" + ticketId).header("Authorization", bearer(tokenFor("otro@mail.com"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(json(patch("/api/v1/tickets/" + ticketId).header("Authorization", bearer(seller)),
                        "{\"listingPrice\":250,\"status\":\"PAUSED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"))
                .andExpect(jsonPath("$.data.listingPrice").value(250));

        mockMvc.perform(delete("/api/v1/tickets/" + ticketId).header("Authorization", bearer(seller)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/tickets/mine").header("Authorization", bearer(seller)))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    // ---- Phase 3: offers, purchase and held payment ----

    private String listTicket(String sellerToken, String username, int price) throws Exception {
        mockMvc.perform(json(patch("/api/v1/users/profile").header("Authorization", bearer(sellerToken)),
                "{\"username\":\"" + username + "\"}"));
        return call(json(post("/api/v1/tickets").header("Authorization", bearer(sellerToken)),
                "{\"eventId\":\"" + COLDPLAY + "\",\"section\":\"Campo\",\"rowSeat\":\"General\","
                        + "\"originalPrice\":300,\"listingPrice\":" + price + ",\"quantity\":1}"))
                .at("/data/id").asText();
    }

    @Test
    void buyNow_pay_confirm_releasesToSeller() throws Exception {
        String seller = tokenFor("vende3@mail.com");
        String buyer = tokenFor("compra3@mail.com");
        String ticketId = listTicket(seller, "vende3", 200);

        JsonNode order = call(post("/api/v1/orders/buy/" + ticketId).header("Authorization", bearer(buyer)));
        String orderId = order.at("/data/id").asText();
        org.assertj.core.api.Assertions.assertThat(order.at("/data/status").asText()).isEqualTo("PENDING_PAYMENT");
        org.assertj.core.api.Assertions.assertThat(order.at("/data/platformFee").decimalValue()).isEqualByComparingTo("20");

        // Reserved: nobody else can buy it
        mockMvc.perform(post("/api/v1/orders/buy/" + ticketId).header("Authorization", bearer(tokenFor("otro3@mail.com"))))
                .andExpect(status().isBadRequest());
        // Seller cannot pay the buyer's order
        mockMvc.perform(post("/api/v1/orders/" + orderId + "/pay").header("Authorization", bearer(seller)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/orders/" + orderId + "/pay").header("Authorization", bearer(buyer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PAID"))
                .andExpect(jsonPath("$.data.ticket.status").value("SOLD"));
        mockMvc.perform(get("/api/v1/events/" + COLDPLAY + "/market"))
                .andExpect(jsonPath("$.data.lastSale").isNumber());

        mockMvc.perform(post("/api/v1/orders/" + orderId + "/confirm").header("Authorization", bearer(buyer)))
                .andExpect(jsonPath("$.data.status").value("RELEASED"));
        mockMvc.perform(get("/api/v1/orders/sales").header("Authorization", bearer(seller)))
                .andExpect(jsonPath("$.data[0].id").value(orderId))
                .andExpect(jsonPath("$.data[0].sellerPayout").value(180.0));
        mockMvc.perform(get("/api/v1/orders/purchases").header("Authorization", bearer(buyer)))
                .andExpect(jsonPath("$.data[0].status").value("RELEASED"));
    }

    @Test
    void lowOffer_waits_thenPriceDropClosesTheSale() throws Exception {
        String seller = tokenFor("vende4@mail.com");
        String buyer = tokenFor("compra4@mail.com");
        String ticketId = listTicket(seller, "vende4", 300);

        JsonNode offer = call(json(post("/api/v1/tickets/" + ticketId + "/offers").header("Authorization", bearer(buyer)),
                "{\"amount\":260}"));
        org.assertj.core.api.Assertions.assertThat(offer.at("/data/status").asText()).isEqualTo("PENDING");
        org.assertj.core.api.Assertions.assertThat(offer.at("/data/order").isMissingNode()
                || offer.at("/data/order").isNull()).isTrue();

        mockMvc.perform(get("/api/v1/tickets/" + ticketId + "/offers").header("Authorization", bearer(buyer)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/tickets/" + ticketId + "/offers").header("Authorization", bearer(seller)))
                .andExpect(jsonPath("$.data[0].amountOffered").value(260.0));

        mockMvc.perform(json(patch("/api/v1/tickets/" + ticketId).header("Authorization", bearer(seller)),
                        "{\"listingPrice\":260}"))
                .andExpect(jsonPath("$.data.status").value("PENDING_PAYMENT"));
        mockMvc.perform(get("/api/v1/offers/mine").header("Authorization", bearer(buyer)))
                .andExpect(jsonPath("$.data[0].status").value("ACCEPTED"));
        mockMvc.perform(get("/api/v1/orders/purchases").header("Authorization", bearer(buyer)))
                .andExpect(jsonPath("$.data[0].totalAmount").value(260.0))
                .andExpect(jsonPath("$.data[0].status").value("PENDING_PAYMENT"));
    }

    @Test
    void offerAtAsk_closesSale_thenDisputeAndAdminRefund() throws Exception {
        String seller = tokenFor("vende5@mail.com");
        String buyer = tokenFor("compra5@mail.com");
        String ticketId = listTicket(seller, "vende5", 150);

        JsonNode offer = call(json(post("/api/v1/tickets/" + ticketId + "/offers").header("Authorization", bearer(buyer)),
                "{\"amount\":170}"));
        String orderId = offer.at("/data/order/id").asText();
        org.assertj.core.api.Assertions.assertThat(offer.at("/data/order/totalAmount").decimalValue())
                .isEqualByComparingTo("150");

        mockMvc.perform(post("/api/v1/orders/" + orderId + "/pay").header("Authorization", bearer(buyer)));
        mockMvc.perform(post("/api/v1/orders/" + orderId + "/dispute").header("Authorization", bearer(buyer)))
                .andExpect(jsonPath("$.data.status").value("DISPUTED"));

        mockMvc.perform(post("/api/v1/orders/" + orderId + "/refund").header("Authorization", bearer(buyer)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/orders/" + orderId + "/refund")
                        .header("Authorization", bearer(tokenFor("admin@revente.com"))))
                .andExpect(jsonPath("$.data.status").value("REFUNDED"));
    }

    private static String code(String secret) throws Exception {
        return new DefaultCodeGenerator().generate(secret, new SystemTimeProvider().getTime() / 30);
    }
}
