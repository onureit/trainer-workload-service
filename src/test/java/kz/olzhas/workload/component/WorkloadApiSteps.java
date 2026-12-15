package kz.olzhas.workload.component;

import com.fasterxml.jackson.databind.JsonNode;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import kz.olzhas.workload.TestTokens;
import kz.olzhas.workload.messaging.ActionType;
import kz.olzhas.workload.messaging.TrainerWorkloadMessage;
import kz.olzhas.workload.service.TrainerWorkloadService;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class WorkloadApiSteps {
    private final WorkloadApiClient api;
    private final TrainerWorkloadService service;
    private final ScenarioState state;

    public WorkloadApiSteps(WorkloadApiClient api, TrainerWorkloadService service, ScenarioState state) {
        this.api = api;
        this.service = service;
        this.state = state;
    }

    @ParameterType("no token|a malformed token|a token signed with another key|an expired token")
    public String token(String kind) {
        return switch (kind) {
            case "no token" -> null;
            case "a malformed token" -> "not-a-jwt";
            case "a token signed with another key" -> TestTokens.signedWith("another-secret-key-with-at-least-32-bytes!");
            case "an expired token" -> TestTokens.expired("Jane.Doe");
            default -> throw new IllegalArgumentException(kind);
        };
    }

    @Given("trainer {string} named {string} has these trainings:")
    public void trainerHasTheseTrainings(String username, String fullName, DataTable trainings) {
        String[] name = fullName.split(" ");
        for (Map<String, String> training : trainings.asMaps()) {
            service.process(new TrainerWorkloadMessage(username, name[0], name[1], true,
                    LocalDate.parse(training.get("date")), Integer.parseInt(training.get("minutes")),
                    ActionType.ADD));
        }
    }

    @When("trainer {string} requests the workload of {string}")
    public void trainerRequestsTheWorkload(String caller, String username) {
        state.setResponse(api.get("/" + username, TestTokens.user(caller)));
    }

    @When("a Gym service requests the workload of {string}")
    public void aServiceRequestsTheWorkload(String username) {
        state.setResponse(api.get("/" + username, TestTokens.service()));
    }

    @When("trainer {string} requests the workload of {string} for month {word} of {word}")
    public void trainerRequestsTheMonthlyWorkload(String caller, String username, String month, String year) {
        state.setResponse(api.get(monthPath(username, month, year), TestTokens.user(caller)));
    }

    @When("a Gym service requests the workload of {string} for month {word} of {word}")
    public void aServiceRequestsTheMonthlyWorkload(String username, String month, String year) {
        state.setResponse(api.get(monthPath(username, month, year), TestTokens.service()));
    }

    @When("a Gym service searches for trainers named {string} {string}")
    public void aServiceSearches(String firstName, String lastName) {
        state.setResponse(api.get(searchQuery(firstName, lastName), TestTokens.service()));
    }

    @When("trainer {string} searches for trainers named {string} {string}")
    public void aTrainerSearches(String caller, String firstName, String lastName) {
        state.setResponse(api.get(searchQuery(firstName, lastName), TestTokens.user(caller)));
    }

    @When("a Gym service searches for trainers with only the first name {string}")
    public void aServiceSearchesWithOnlyTheFirstName(String firstName) {
        state.setResponse(api.get("?firstName=" + encode(firstName), TestTokens.service()));
    }

    @When("the workload of {string} is requested with {token}")
    public void theWorkloadIsRequestedWith(String username, String token) {
        state.setResponse(api.get("/" + username, token));
    }

    @Then("the workload of {string} named {string} contains:")
    public void theWorkloadContains(String username, String fullName, DataTable expected) {
        JsonNode body = state.body();
        assertThat(body.path("trainerUsername").asText()).isEqualTo(username);
        assertThat(body.path("trainerFirstName").asText() + " " + body.path("trainerLastName").asText())
                .isEqualTo(fullName);
        assertThat(body.path("trainerStatus").asBoolean()).isTrue();

        List<List<String>> months = new ArrayList<>();
        months.add(List.of("year", "month", "minutes"));
        for (JsonNode year : body.path("years")) {
            for (JsonNode month : year.path("months")) {
                months.add(List.of(year.path("year").asText(), month.path("month").asText(),
                        month.path("trainingSummaryDuration").asText()));
            }
        }
        expected.diff(DataTable.create(months));
    }

    @Then("the month summary of {string} for month {int} of {int} is {int} minutes")
    public void theMonthSummaryIs(String username, int month, int year, int minutes) {
        JsonNode body = state.body();

        assertThat(body.path("trainerUsername").asText()).isEqualTo(username);
        assertThat(body.path("year").asInt()).isEqualTo(year);
        assertThat(body.path("month").asInt()).isEqualTo(month);
        assertThat(body.path("trainingSummaryDuration").asInt()).isEqualTo(minutes);
    }

    @Then("the search returns the trainers {string}")
    public void theSearchReturnsTheTrainers(String usernames) {
        List<String> found = new ArrayList<>();
        state.body().forEach(trainer -> found.add(trainer.path("trainerUsername").asText()));

        assertThat(found).containsExactlyInAnyOrderElementsOf(Arrays.asList(usernames.split(",\\s*")));
    }

    @Then("the search returns no trainers")
    public void theSearchReturnsNoTrainers() {
        assertThat(state.body()).isEmpty();
    }

    private static String monthPath(String username, String month, String year) {
        return "/" + username + "/years/" + year + "/months/" + month;
    }

    private static String searchQuery(String firstName, String lastName) {
        return "?firstName=" + encode(firstName) + "&lastName=" + encode(lastName);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
