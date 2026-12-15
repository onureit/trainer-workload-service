package kz.olzhas.workload.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

@Schema(description = "A training added to or removed from a trainer's schedule")
public record TrainerWorkloadRequest(
        @Schema(example = "Jane.Doe") @NotBlank String trainerUsername,
        @Schema(example = "Jane") @NotBlank String trainerFirstName,
        @Schema(example = "Doe") @NotBlank String trainerLastName,
        @Schema(example = "true") @NotNull Boolean isActive,
        @Schema(example = "2026-12-20") @NotNull LocalDate trainingDate,
        @Schema(example = "60", description = "Minutes") @NotNull @Positive Integer trainingDuration,
        @Schema(example = "ADD") @NotNull ActionType actionType) {
}
