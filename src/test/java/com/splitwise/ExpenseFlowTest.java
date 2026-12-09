package com.splitwise;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitwise.expense.ExpenseDtos.ExpenseResponse;
import com.splitwise.group.GroupDtos.GroupResponse;

/**
 * End-to-end against a REAL Postgres (Testcontainers) with the REAL Flyway migrations.
 * Requires Docker to be running. This is what proves entities and schema actually agree.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ExpenseFlowTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Test
    void indivisibleEqualSplitSumsExactlyToTheExpense() throws Exception {
        String aliceToken = register("alice");
        String bobEmail = email("bob");
        register(bobEmail, "Bob");

        GroupResponse group = createGroup(aliceToken);
        GroupResponse withBob = json.readValue(
                send(post("/api/groups/" + group.id() + "/members"), aliceToken, """
                        {"email": "%s"}""".formatted(bobEmail)).andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString(), GroupResponse.class);

        UUID alice = withBob.members().stream().filter(m -> m.displayName().equals("alice")).findFirst().orElseThrow().userId();
        UUID bob = withBob.members().stream().filter(m -> m.displayName().equals("Bob")).findFirst().orElseThrow().userId();

        String body = """
                {"description": "Dinner", "amount": 100.01, "paidBy": "%s", "splitType": "EQUAL",
                 "participants": [{"userId": "%s"}, {"userId": "%s"}]}""".formatted(alice, alice, bob);
        ExpenseResponse expense = json.readValue(
                send(post("/api/groups/" + group.id() + "/expenses"), aliceToken, body)
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                ExpenseResponse.class);

        BigDecimal total = expense.splits().stream().map(s -> s.amountOwed()).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, total.compareTo(new BigDecimal("100.01")));
        assertEquals(2, expense.splits().size());
    }

    @Test
    void exactSplitThatDoesNotAddUpIsRejected() throws Exception {
        String token = register("carol");
        GroupResponse group = createGroup(token);
        UUID carol = group.members().get(0).userId();

        String body = """
                {"description": "Taxi", "amount": 30.00, "paidBy": "%s", "splitType": "EXACT",
                 "participants": [{"userId": "%s", "value": 10.00}]}""".formatted(carol, carol);
        send(post("/api/groups/" + group.id() + "/expenses"), token, body).andExpect(status().isBadRequest());
    }

    @Test
    void moreThanTwoDecimalPlacesIsRejectedNotRounded() throws Exception {
        String token = register("dave");
        GroupResponse group = createGroup(token);
        UUID dave = group.members().get(0).userId();

        String body = """
                {"description": "Coffee", "amount": 10.005, "paidBy": "%s", "splitType": "EQUAL",
                 "participants": [{"userId": "%s"}]}""".formatted(dave, dave);
        send(post("/api/groups/" + group.id() + "/expenses"), token, body).andExpect(status().isBadRequest());
    }

    @Test
    void nonMemberCannotSeeGroupAndAnonymousIsUnauthorized() throws Exception {
        String owner = register("erin");
        String outsider = register("frank");
        GroupResponse group = createGroup(owner);

        send(get("/api/groups/" + group.id()), outsider, null).andExpect(status().isNotFound());
        mvc.perform(get("/api/groups/" + group.id())).andExpect(status().isUnauthorized());
    }

    @Test
    void duplicateRegistrationIsRejected() throws Exception {
        String email = email("gina");
        register(email, "Gina");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "displayName": "Gina 2", "password": "password123"}""".formatted(email.toUpperCase())))
                .andExpect(status().isConflict());
    }

    // ---- helpers ----

    private static String email(String name) {
        return name + "-" + UUID.randomUUID() + "@example.com";
    }

    private String register(String displayName) throws Exception {
        return register(email(displayName), displayName);
    }

    private String register(String email, String displayName) throws Exception {
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                        {"email": "%s", "displayName": "%s", "password": "password123"}""".formatted(email, displayName)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(response);
        return node.get("accessToken").asText();
    }

    private GroupResponse createGroup(String token) throws Exception {
        return json.readValue(send(post("/api/groups"), token, """
                {"name": "Trip", "currency": "USD"}""").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), GroupResponse.class);
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String token, String body) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request);
    }
}
