package dev.alston.rules;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD) // each test starts from the seeded rules
class RulesApiTest {

    @Autowired MockMvc mvc;

    static final String LOANS = """
            [{"id":"a","score":760,"ltv":70},
             {"id":"b","score":700,"ltv":90},
             {"id":"c","score":580,"ltv":85}]""";

    ResultActions postAs(String user, String path, String json) throws Exception {
        return mvc.perform(post(path).with(httpBasic(user, user))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // --- role-based access ---

    @Test void anonymousIsRejected() throws Exception {
        mvc.perform(get("/rules/champion")).andExpect(status().isUnauthorized());
    }

    @Test void viewerCanReadButNotEdit() throws Exception {
        mvc.perform(get("/rules/champion").with(httpBasic("viewer", "viewer"))).andExpect(status().isOk());
        postAs("viewer", "/rules/challenger",
                "{\"name\":\"x\",\"minScore\":300,\"maxScore\":620,\"minLtv\":0,\"maxLtv\":98,\"rateBps\":150}")
                .andExpect(status().isForbidden());
    }

    @Test void authorCannotPromote() throws Exception {
        postAs("author", "/rules/promote", LOANS).andExpect(status().isForbidden());
    }

    // --- guardrails on business-authored rules ---

    @Test void rejectsOverlappingRule() throws Exception {
        postAs("author", "/rules/challenger",
                "{\"name\":\"overlap\",\"minScore\":700,\"maxScore\":760,\"minLtv\":0,\"maxLtv\":80,\"rateBps\":30}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("overlaps rule: prime-low-ltv"));
    }

    @Test void rejectsEmptyBand() throws Exception {
        postAs("author", "/rules/challenger",
                "{\"name\":\"empty\",\"minScore\":600,\"maxScore\":600,\"minLtv\":0,\"maxLtv\":80,\"rateBps\":30}")
                .andExpect(status().isBadRequest());
    }

    @Test void rejectsOutOfRangeRate() throws Exception {
        postAs("author", "/rules/challenger",
                "{\"name\":\"huge\",\"minScore\":300,\"maxScore\":620,\"minLtv\":0,\"maxLtv\":98,\"rateBps\":9000}")
                .andExpect(status().isBadRequest());
    }

    // --- champion / challenger ---

    @Test void compareShowsOnlyLoansThatChange() throws Exception {
        postAs("author", "/rules/challenger",
                "{\"name\":\"subprime\",\"minScore\":300,\"maxScore\":620,\"minLtv\":0,\"maxLtv\":98,\"rateBps\":150}")
                .andExpect(status().isCreated());

        postAs("author", "/rules/compare", LOANS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loans").value(3))
                .andExpect(jsonPath("$.changed").value(1))
                .andExpect(jsonPath("$.unpricedChampion").value(1))
                .andExpect(jsonPath("$.unpricedChallenger").value(0))
                .andExpect(jsonPath("$.diffs[0].loanId").value("c"))
                .andExpect(jsonPath("$.diffs[0].challengerBps").value(150));
    }

    @Test void promoteRefusesToDropCoverage() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/rules/challenger/prime-low-ltv").with(httpBasic("admin", "admin")))
                .andExpect(status().isNoContent());

        postAs("admin", "/rules/promote", LOANS)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("challenger leaves loan a unpriced"));
    }

    @Test void adminPromotesChallenger() throws Exception {
        postAs("admin", "/rules/challenger",
                "{\"name\":\"subprime\",\"minScore\":300,\"maxScore\":620,\"minLtv\":0,\"maxLtv\":98,\"rateBps\":150}")
                .andExpect(status().isCreated());
        postAs("admin", "/rules/promote", LOANS).andExpect(status().isOk());
        mvc.perform(get("/rules/champion").with(httpBasic("viewer", "viewer")))
                .andExpect(jsonPath("$.length()").value(5));
    }
}
