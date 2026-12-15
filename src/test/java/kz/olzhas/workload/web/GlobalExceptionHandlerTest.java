package kz.olzhas.workload.web;

import kz.olzhas.workload.web.dto.ErrorResponse;
import kz.olzhas.workload.web.error.GlobalExceptionHandler;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/workloads");

    @Test
    void nullPointerIsABadRequestWithoutDetails() {
        ResponseEntity<ErrorResponse> response = handler.handleBadInput(new NullPointerException("secret"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().message()).doesNotContain("secret");
    }

    @Test
    void unexpectedErrorsAreNotReportedAsInternalServerErrors() {
        ResponseEntity<ErrorResponse> response =
                handler.handleUnexpected(new IllegalStateException("db password leaked"), request);

        assertThat(response.getStatusCode().value()).isEqualTo(503);
        assertThat(response.getBody().message()).doesNotContain("password");
    }
}
