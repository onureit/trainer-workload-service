package kz.olzhas.workload.component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.TextNode;

import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import kz.olzhas.workload.messaging.ActionType;
import kz.olzhas.workload.messaging.TrainerWorkloadMessage;
import kz.olzhas.workload.model.TrainerWorkload;
import kz.olzhas.workload.repository.TrainerWorkloadRepository;
import kz.olzhas.workload.service.TrainerWorkloadService;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class WorkloadEventSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String MISSING = "(missing)";

    private final WorkloadEventPublisher publisher;
    private final TrainerWorkloadService service;
    private final TrainerWorkloadRepository repository;

    public WorkloadEventSteps(WorkloadEventPublisher publisher, TrainerWorkloadService service,
            TrainerWorkloadRepository repository) {
        this.publisher = publisher;
        this.service = service;
        this.repository = repository;
    }

    @Given("{string} already has {int} minutes on {date}")
    public void alreadyHasMinutesOn(String username, int minutes, LocalDate date) {
        service.process(new TrainerWorkloadMessage(username, firstName(username), lastName(username), true, date,
                minutes, ActionType.ADD));
    }

    @When("Gym CRM publishes a(n) {string} event for trainer {string} with {int} minutes on {date}")
    public void gymCrmPublishesAnEvent(String action, String username, int minutes, LocalDate date) {
        ObjectNode event = validEvent(username);
        event.put("trainingDate", date.toString());
        event.put("trainingDuration", minutes);
        event.put("actionType", action);
        publisher.publishAndAwaitProcessing(username, event.toString());
    }

    @When("Gym CRM publishes an event with:")
    public void gymCrmPublishesAnEventWith(Map<String, String> fields) {
        ObjectNode event = JSON.createObjectNode();
        fields.forEach((field, value) -> event.set(field, jsonValue(value)));
        publisher.publishAndAwaitProcessing(fields.get("trainerUsername"), event.toString());
    }

    @When("Gym CRM publishes an event for trainer {string} where {string} is {string}")
    public void gymCrmPublishesAnEventWhere(String username, String field, String value) {
        ObjectNode event = validEvent(username);
        if (MISSING.equals(value)) {
            event.remove(field);
        } else {
            event.set(field, jsonValue(value));
        }
        publisher.publishAndAwaitProcessing(username, event.toString());
    }

    @When("Gym CRM publishes the message {string} for trainer {string}")
    public void gymCrmPublishesTheMessage(String message, String username) {
        publisher.publishAndAwaitProcessing(username, message);
    }

    @Then("the summary of {string} is stored with name {string} and status {string}")
    public void theSummaryIsStoredWith(String username, String fullName, String status) {
        TrainerWorkload stored = stored(username);

        assertThat(stored.getFirstName() + " " + stored.getLastName()).isEqualTo(fullName);
        assertThat(stored.isActive()).isEqualTo("active".equals(status));
    }

    @Then("{string} has {int} minutes in month {int} of {int}")
    public void hasMinutesInMonth(String username, int minutes, int month, int year) {
        assertThat(stored(username).getMonthlyDuration(year, month)).isEqualTo(minutes);
    }

    @Then("the summary of {string} has no months")
    public void theSummaryHasNoMonths(String username) {
        assertThat(stored(username).getYears()).isEmpty();
    }

    @Then("the event is skipped and nothing is stored for {string}")
    public void theEventIsSkipped(String username) {
        assertThat(repository.findByUsername(username)).isEmpty();
        assertThat(repository.count()).as("no document was created by the skipped event").isZero();
    }

    private TrainerWorkload stored(String username) {
        return repository.findByUsername(username)
                .orElseThrow(() -> new AssertionError("No summary stored for " + username));
    }

    private static ObjectNode validEvent(String username) {
        ObjectNode event = JSON.createObjectNode();
        event.put("trainerUsername", username);
        event.put("trainerFirstName", firstName(username));
        event.put("trainerLastName", lastName(username));
        event.put("isActive", true);
        event.put("trainingDate", "2026-12-20");
        event.put("trainingDuration", 60);
        event.put("actionType", "ADD");

        return event;
    }

    /** Numbers and booleans keep their JSON type; anything else, including an empty cell, is a string. */
    private static JsonNode jsonValue(String value) {
        if (value.isEmpty()) {
            return TextNode.valueOf(value);
        }
        try {
            JsonNode parsed = JSON.readTree(value);

            return parsed.isNumber() || parsed.isBoolean() ? parsed : TextNode.valueOf(value);
        } catch (JsonProcessingException e) {
            return TextNode.valueOf(value);
        }
    }

    private static String firstName(String username) {
        return username.substring(0, username.indexOf('.'));
    }

    private static String lastName(String username) {
        return username.substring(username.indexOf('.') + 1).replaceAll("\\d+$", "");
    }
}
