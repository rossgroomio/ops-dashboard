package com.marlowefinch.ops;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** The JSON API through MockMvc, plus one real HTTP call to observe the error path. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class DashboardControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TestRestTemplate http;

    @Test
    void healthReportsUpAndTheFixedToday() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.today").value("2026-09-21"));
    }

    @Test
    void kpisDefaultToTheLast30DaysEndingToday() throws Exception {
        mvc.perform(get("/api/kpis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-08-22"))
                .andExpect(jsonPath("$.to").value("2026-09-21"))
                .andExpect(jsonPath("$.onTimeRate").value(0.937))
                .andExpect(jsonPath("$.openTickets").value(114))
                .andExpect(jsonPath("$.revenue").value(360095.5))
                .andExpect(jsonPath("$.orders").value(624));
    }

    @Test
    void kpisAcceptAnExplicitRange() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2026-07-01").param("to", "2026-07-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-07-01"))
                .andExpect(jsonPath("$.to").value("2026-07-31"))
                .andExpect(jsonPath("$.orders").value(679))
                .andExpect(jsonPath("$.revenue").value(480209.5));
    }

    @Test
    void onTimeReturnsOneRowPerCarrier() throws Exception {
        mvc.perform(get("/api/deliveries/on-time"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[1].carrier").value("Kessler Logistics"))
                .andExpect(jsonPath("$[1].delivered").value(265))
                .andExpect(jsonPath("$[1].onTime").value(238))
                .andExpect(jsonPath("$[1].rate").value(0.8981));
    }

    @Test
    void lateReturnsOrderCarrierDatesAndDaysLateAndRespectsTheLimit() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("from", "2026-09-14").param("to", "2026-09-21").param("limit", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].orderRef").isString())
                .andExpect(jsonPath("$[0].carrier").isString())
                .andExpect(jsonPath("$[0].promisedDate").isString())
                .andExpect(jsonPath("$[0].deliveredDate").isString())
                .andExpect(jsonPath("$[0].daysLate").isNumber());
    }

    /** Previously returned 200 with an empty list; since TODO-232 a backwards range is a 400. */
    @Test
    void lateWithFromAfterToIsRejectedWith400() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("from", "2026-09-21").param("to", "2026-09-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains("from must be on or before to")));
    }

    @Test
    void ticketsByCategoryReturnsOpenAndTotalPerCategory() throws Exception {
        mvc.perform(get("/api/tickets/by-category"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].category").value("Delivery delay"))
                .andExpect(jsonPath("$[0].open").value(41))
                .andExpect(jsonPath("$[0].total").value(90));
    }

    @Test
    void vendorsIncludeDaysUntilContractEndAndTheNoticeWindowFlag() throws Exception {
        mvc.perform(get("/api/vendors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[0].name").value("Volta Parts GmbH"))
                .andExpect(jsonPath("$[0].contractEnd").value("2026-10-15"))
                .andExpect(jsonPath("$[0].noticeDays").value(30))
                .andExpect(jsonPath("$[0].daysUntilContractEnd").value(24))
                .andExpect(jsonPath("$[0].inNoticeWindow").value(true))
                .andExpect(jsonPath("$[7].inNoticeWindow").value(false));
    }

    /**
     * Previously documented that a malformed date produced a 500. Since TODO-232 the client
     * gets a 400 with an errors list. (A real HTTP call is used here so the rendered error
     * response is observed exactly as a client sees it.)
     */
    @Test
    void malformedFromProducesA400WithAnErrorsBody() {
        ResponseEntity<String> response = http.getForEntity("/api/kpis?from=next-tuesday", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue();
        assertThat(response.getBody()).isEqualTo("{\"errors\":[\"from must be an ISO date (YYYY-MM-DD)\"]}");
    }

    // --- TODO-232 validation ---

    private static final String FROM_FORMAT = "from must be an ISO date (YYYY-MM-DD)";
    private static final String TO_FORMAT = "to must be an ISO date (YYYY-MM-DD)";
    private static final String ORDER = "from must be on or before to";
    private static final String SPAN = "range must span at most 366 days";
    private static final String LIMIT = "limit must be an integer between 1 and 500";

    // AC-1
    @Test
    void malformedToIsRejected() throws Exception {
        mvc.perform(get("/api/kpis").param("to", "21/09/2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(TO_FORMAT)));
    }

    // AC-1 edge case: well-formed but impossible calendar date
    @Test
    void impossibleDateIsRejected() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2026-02-30").param("to", "2026-03-15"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(FROM_FORMAT)));
    }

    // AC-1 + AC-4: both malformed gives both format messages, from first
    @Test
    void bothDatesMalformedGiveTwoErrorsInOrder() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "yesterday").param("to", "2026-13-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(FROM_FORMAT, TO_FORMAT)));
    }

    // AC-2
    @Test
    void fromAfterToIsRejected() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2026-09-10").param("to", "2026-09-09"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(ORDER)));
    }

    // AC-2 edge case: a single-day range is allowed
    @Test
    void fromEqualToIsAccepted() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2026-09-21").param("to", "2026-09-21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-09-21"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    // AC-2 boundary: 366 days passes
    @Test
    void a366DayRangeIsAccepted() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2025-09-20").param("to", "2026-09-21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2025-09-20"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    // AC-2 boundary: 367 days fails
    @Test
    void a367DayRangeIsRejected() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "2025-09-19").param("to", "2026-09-21"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(SPAN)));
    }

    // AC-2: blank means default
    @Test
    void blankFromStillUsesTheDefault() throws Exception {
        mvc.perform(get("/api/kpis").param("from", "").param("to", "2026-09-21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-08-22"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    // AC-2: defaults apply before the order check (from defaults to 2026-08-22)
    @Test
    void toBeforeTheDefaultFromIsRejected() throws Exception {
        mvc.perform(get("/api/kpis").param("to", "2026-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(ORDER)));
    }

    // AC-3
    @ParameterizedTest
    @ValueSource(strings = {"0", "501", "abc", "-1", "99999999"})
    void outOfRangeOrNonNumericLimitIsRejectedInOurErrorsShape(String limit) throws Exception {
        mvc.perform(get("/api/deliveries/late").param("limit", limit))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(LIMIT)));
    }

    // AC-3 boundaries
    @Test
    void limitOneIsAccepted() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void limitFiveHundredIsAccepted() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("limit", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    // AC-3: default stays 20
    @Test
    void missingLimitDefaultsTo20() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("from", "2025-09-21").param("to", "2026-09-21"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(20)));
    }

    // AC-4: several problems, several entries, in order
    @Test
    void badFromAndBadLimitGiveTwoEntriesInOrder() throws Exception {
        mvc.perform(get("/api/deliveries/late").param("from", "next-tuesday").param("limit", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(FROM_FORMAT, LIMIT)));
    }

    // AC-4: every endpoint that takes the date parameters applies the rules
    @ParameterizedTest
    @ValueSource(strings = {"/api/kpis", "/api/deliveries/on-time", "/api/deliveries/late", "/api/tickets/by-category"})
    void everyEndpointRejectsABadDate(String path) throws Exception {
        mvc.perform(get(path).param("from", "next-tuesday"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(FROM_FORMAT)));
    }
}
