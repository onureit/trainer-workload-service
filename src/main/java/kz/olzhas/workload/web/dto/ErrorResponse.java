package kz.olzhas.workload.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import kz.olzhas.workload.web.filter.TransactionIdFilter;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;

import java.time.Instant;

@Schema(description = "Error body returned by every endpoint")
public record ErrorResponse(
        Instant timestamp,
        @Schema(example = "404") int status,
        @Schema(example = "Not Found") String error,
        @Schema(example = "No workload recorded for trainer Jane.Doe.") String message,
        @Schema(example = "/api/v1/workloads/Jane.Doe") String path,
        @Schema(description = "Id to find this request in the logs") String transactionId) {

    public static ErrorResponse of(HttpStatus status, String message, String path) {
        return new ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(), message,
                path, MDC.get(TransactionIdFilter.MDC_KEY));
    }
}
