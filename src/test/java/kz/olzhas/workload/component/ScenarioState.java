package kz.olzhas.workload.component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** What one scenario has done so far; a new instance is created for every scenario. */
public class ScenarioState {
    private static final ObjectMapper JSON = new ObjectMapper();

    private HttpResponse<String> response;

    public void setResponse(HttpResponse<String> response) {
        this.response = response;
    }

    public HttpResponse<String> response() {
        assertThat(response).as("a request was sent in this scenario").isNotNull();

        return response;
    }

    public JsonNode body() {
        try {
            return JSON.readTree(response().body());
        } catch (JsonProcessingException e) {
            throw new AssertionError("Response is not JSON: " + response().body(), e);
        }
    }
}
