package kz.olzhas.workload.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import kz.olzhas.workload.model.TrainerWorkload;

import java.util.List;

@Schema(description = "Monthly training minutes of a trainer, grouped by year")
public record TrainerWorkloadResponse(
        @Schema(example = "Jane.Doe") String trainerUsername,
        @Schema(example = "Jane") String trainerFirstName,
        @Schema(example = "Doe") String trainerLastName,
        @Schema(example = "true") boolean trainerStatus,
        List<YearWorkload> years) {

    public static TrainerWorkloadResponse from(TrainerWorkload workload) {
        List<YearWorkload> years = workload.getYears().stream()
                .map(year -> new YearWorkload(year.getYear(), year.getMonths().stream()
                        .map(month -> new MonthWorkload(month.getMonth(), month.getTrainingSummaryDuration()))
                        .toList()))
                .toList();

        return new TrainerWorkloadResponse(workload.getUsername(), workload.getFirstName(),
                workload.getLastName(), workload.isActive(), years);
    }

    public record YearWorkload(@Schema(example = "2026") int year, List<MonthWorkload> months) {
    }

    public record MonthWorkload(
            @Schema(example = "12") int month,
            @Schema(example = "120", description = "Minutes") int trainingSummaryDuration) {
    }
}
