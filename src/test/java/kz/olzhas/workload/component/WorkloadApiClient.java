package kz.olzhas.workload.component;

import org.springframework.core.env.Environment;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Calls the running service over real HTTP, as Gym CRM or a trainer's browser would. */
public class WorkloadApiClient {
    public static final String BASE_PATH = "/api/v1/workloads";

    private final HttpClient client = HttpClient.newHttpClient();
    private final Environment environment;

    WorkloadApiClient(Environment environment) {
        this.environment = environment;
    }

    /** Sends a GET to {@code BASE_PATH + path}; {@code token} may be {@code null} for an anonymous call. */
    public HttpResponse<String> get(String path, String token) {
        String port = environment.getRequiredProperty("local.server.port");
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + BASE_PATH + path))
                .GET();
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        try {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling the service", e);
        }
    }
}
