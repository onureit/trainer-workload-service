package kz.olzhas.workload.web;

import kz.olzhas.workload.MongoTestContainer;
import kz.olzhas.workload.TestTokens;
import kz.olzhas.workload.messaging.ActionType;
import kz.olzhas.workload.messaging.TrainerWorkloadMessage;
import kz.olzhas.workload.service.TrainerWorkloadService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(MongoTestContainer.class)
class WorkloadApiTest {
    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final String URL = "/api/v1/workloads";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TrainerWorkloadService service;

    @Test
    void serviceTokenCanReadTheWorkload() throws Exception {
        String trainer = newTrainer();
        record(trainer, ActionType.ADD, 60);
        record(trainer, ActionType.ADD, 30);

        mvc.perform(get(URL + "/" + trainer).header("Authorization", "Bearer " + TestTokens.service()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainerUsername").value(trainer))
                .andExpect(jsonPath("$.trainerStatus").value(true))
                .andExpect(jsonPath("$.years[0].year").value(2026))
                .andExpect(jsonPath("$.years[0].months[0].month").value(12))
                .andExpect(jsonPath("$.years[0].months[0].trainingSummaryDuration").value(90));
    }

    @Test
    void deletedTrainingsAreSubtracted() throws Exception {
        String trainer = newTrainer();
        record(trainer, ActionType.ADD, 60);
        record(trainer, ActionType.DELETE, 60);

        monthly(trainer, TestTokens.service(), "2026/months/12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainingSummaryDuration").value(0));
    }

    @Test
    void trainersCanReadOnlyTheirOwnWorkload() throws Exception {
        String trainer = newTrainer();
        record(trainer, ActionType.ADD, 45);

        monthly(trainer, TestTokens.user(trainer), "2026/months/12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainingSummaryDuration").value(45));
        monthly(trainer, TestTokens.user("Someone.Else"), "2026/months/12")
                .andExpect(status().isForbidden());
    }

    @Test
    void readingRequiresAValidToken() throws Exception {
        mvc.perform(get(URL + "/Jane.Doe"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("A valid Bearer token is required."));
        mvc.perform(get(URL + "/Jane.Doe").header("Authorization", "Bearer forged"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void workloadCanNoLongerBeUpdatedOverRest() throws Exception {
        mvc.perform(post(URL).header("Authorization", "Bearer " + TestTokens.service())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void servicesCanFindTrainersByFirstAndLastName() throws Exception {
        String trainer = newTrainer();
        service.process(new TrainerWorkloadMessage(trainer, "Searchable", "Person", true, LocalDate.of(2026, 12, 20),
                25, ActionType.ADD));

        mvc.perform(get(URL).param("firstName", "Searchable").param("lastName", "Person")
                        .header("Authorization", "Bearer " + TestTokens.service()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].trainerUsername").value(trainer))
                .andExpect(jsonPath("$[0].years[0].months[0].trainingSummaryDuration").value(25));
        mvc.perform(get(URL).param("firstName", "Searchable").param("lastName", "Person")
                        .header("Authorization", "Bearer " + TestTokens.user(trainer)))
                .andExpect(status().isForbidden());
        mvc.perform(get(URL).param("firstName", "Searchable")
                        .header("Authorization", "Bearer " + TestTokens.service()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidPathsAreBadRequests() throws Exception {
        String trainer = newTrainer();
        record(trainer, ActionType.ADD, 10);

        monthly(trainer, TestTokens.service(), "2026/months/13")
                .andExpect(status().isBadRequest());
        monthly(trainer, TestTokens.service(), "2026/months/xx")
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownTrainerIsNotFound() throws Exception {
        mvc.perform(get(URL + "/Nobody").header("Authorization", "Bearer " + TestTokens.service()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No workload recorded for trainer Nobody."));
    }

    @Test
    void transactionIdIsReusedFromTheCaller() throws Exception {
        mvc.perform(get(URL + "/Nobody").header("Authorization", "Bearer " + TestTokens.service())
                        .header("X-Transaction-Id", "gym-tx-1"))
                .andExpect(header().string("X-Transaction-Id", "gym-tx-1"))
                .andExpect(jsonPath("$.transactionId").value("gym-tx-1"));
    }

    @Test
    void errorsForUnknownEndpointsAreJson() throws Exception {
        mvc.perform(get("/api/v1/unknown").header("Authorization", "Bearer " + TestTokens.service()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Endpoint does not exist."));
    }

    @Test
    void swaggerContractListsOnlyTheReadEndpoints() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/workloads'].post").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/workloads'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/workloads/{username}/years/{year}/months/{month}'].get")
                        .exists());
    }

    private void record(String trainer, ActionType action, int minutes) {
        service.process(new TrainerWorkloadMessage(trainer, "Jane", "Doe", true, LocalDate.of(2026, 12, 20),
                minutes, action));
    }

    private ResultActions monthly(String trainer, String token, String period) throws Exception {
        return mvc.perform(get(URL + "/" + trainer + "/years/" + period).header("Authorization", "Bearer " + token));
    }

    private static String newTrainer() {
        return "Trainer.N" + SEQUENCE.incrementAndGet();
    }
}
