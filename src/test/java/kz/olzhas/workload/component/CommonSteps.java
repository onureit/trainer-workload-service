package kz.olzhas.workload.component;

import io.cucumber.java.ParameterType;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;

import kz.olzhas.workload.repository.TrainerWorkloadRepository;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

public class CommonSteps {
    private final TrainerWorkloadRepository repository;
    private final ScenarioState state;

    public CommonSteps(TrainerWorkloadRepository repository, ScenarioState state) {
        this.repository = repository;
        this.state = state;
    }

    @ParameterType("\\d{4}-\\d{2}-\\d{2}")
    public LocalDate date(String value) {
        return LocalDate.parse(value);
    }

    @Given("no trainer workload is stored")
    public void noTrainerWorkloadIsStored() {
        repository.deleteAll();
    }

    @Then("the response status is {int}")
    public void theResponseStatusIs(int status) {
        assertThat(state.response().statusCode()).as(state.response().body()).isEqualTo(status);
    }

    @Then("the error message contains {string}")
    public void theErrorMessageContains(String text) {
        assertThat(state.body().path("message").asText()).contains(text);
    }
}
