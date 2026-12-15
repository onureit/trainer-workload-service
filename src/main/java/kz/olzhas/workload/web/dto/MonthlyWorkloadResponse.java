package kz.olzhas.workload.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Training minutes of a trainer in one month")
public record MonthlyWorkloadResponse(
        @Schema(example = "Jane.Doe") String trainerUsername,
        @Schema(example = "2026") int year,
        @Schema(example = "12") int month,
        @Schema(example = "120", description = "Minutes") int trainingSummaryDuration) {
}
