package kz.olzhas.workload.web;

import kz.olzhas.workload.TestTokens;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkloadApiTest {
    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final String URL = "/api/v1/workloads";

    @Autowired
    private MockMvc mvc;

    @Test
    void serviceTokenCanRecordAndReadWorkload() throws Exception {
        String trainer = newTrainer();
        send(trainer, "ADD", 60).andExpect(status().isOk());
        send(trainer, "ADD", 30).andExpect(status().isOk());

        mvc.perform(get(URL + "/" + trainer).header("Authorization", "Bearer " + TestTokens.service()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainerUsername").value(trainer))
                .andExpect(jsonPath("$.trainerStatus").value(true))
                .andExpect(jsonPath("$.years[0].year").value(2026))
                .andExpect(jsonPath("$.years[0].months[0].month").value(12))
                .andExpect(jsonPath("$.years[0].months[0].trainingSummaryDuration").value(90));
    }

    @Test
    void deleteSubtractsTheTraining() throws Exception {
        String trainer = newTrainer();
        send(trainer, "ADD", 60);
        send(trainer, "DELETE", 60).andExpect(status().isOk());

        monthly(trainer, TestTokens.service(), "2026/months/12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainingSummaryDuration").value(0));
    }

    @Test
    void trainersCanReadOnlyTheirOwnWorkload() throws Exception {
        String trainer = newTrainer();
        send(trainer, "ADD", 45);

        monthly(trainer, TestTokens.user(trainer), "2026/months/12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trainingSummaryDuration").value(45));
        monthly(trainer, TestTokens.user("Someone.Else"), "2026/months/12")
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyServicesCanUpdateWorkload() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body("Jane.Doe", "ADD", 60)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("A valid Bearer token is required."));
        mvc.perform(post(URL).header("Authorization", "Bearer " + TestTokens.user("Jane.Doe"))
                        .contentType(MediaType.APPLICATION_JSON).content(body("Jane.Doe", "ADD", 60)))
                .andExpect(status().isForbidden());
        mvc.perform(post(URL).header("Authorization", "Bearer forged")
                        .contentType(MediaType.APPLICATION_JSON).content(body("Jane.Doe", "ADD", 60)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidRequestsAreBadRequests() throws Exception {
        send(newTrainer(), "ADD", -5)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("trainingDuration must be greater than 0"));
        send(newTrainer(), "MOVE", 30)
                .andExpect(status().isBadRequest());
        monthly(newTrainer(), TestTokens.service(), "2026/months/13")
                .andExpect(status().isBadRequest());
        monthly(newTrainer(), TestTokens.service(), "2026/months/xx")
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
        mvc.perform(post(URL).header("Authorization", "Bearer " + TestTokens.service())
                        .header("X-Transaction-Id", "gym-tx-1")
                        .contentType(MediaType.APPLICATION_JSON).content(body(newTrainer(), "ADD", 10)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Transaction-Id", "gym-tx-1"));
    }

    @Test
    void errorsForUnknownEndpointsAndMethodsAreJson() throws Exception {
        String token = "Bearer " + TestTokens.service();
        mvc.perform(get("/api/v1/unknown").header("Authorization", token))
                .andExpect(status().isNotFound());
        mvc.perform(get(URL).header("Authorization", token))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(post(URL).header("Authorization", token).contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void swaggerContractIsPublished() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/workloads'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/workloads/{username}/years/{year}/months/{month}'].get")
                        .exists());
    }

    private ResultActions send(String trainer, String action, int minutes) throws Exception {
        return mvc.perform(post(URL).header("Authorization", "Bearer " + TestTokens.service())
                .contentType(MediaType.APPLICATION_JSON).content(body(trainer, action, minutes)));
    }

    private ResultActions monthly(String trainer, String token, String period) throws Exception {
        return mvc.perform(get(URL + "/" + trainer + "/years/" + period).header("Authorization", "Bearer " + token));
    }

    private static String newTrainer() {
        return "Trainer.N" + SEQUENCE.incrementAndGet();
    }

    private static String body(String trainer, String action, int minutes) {
        return "{\"trainerUsername\":\"" + trainer + "\",\"trainerFirstName\":\"Jane\",\"trainerLastName\":\"Doe\","
                + "\"isActive\":true,\"trainingDate\":\"2026-12-20\",\"trainingDuration\":" + minutes
                + ",\"actionType\":\"" + action + "\"}";
    }
}
