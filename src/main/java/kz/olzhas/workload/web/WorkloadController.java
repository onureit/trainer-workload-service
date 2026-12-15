package kz.olzhas.workload.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import kz.olzhas.workload.service.TrainerWorkloadService;
import kz.olzhas.workload.web.dto.MonthlyWorkloadResponse;
import kz.olzhas.workload.web.dto.TrainerWorkloadResponse;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Validated
@RequestMapping("/api/v1/workloads")
@Tag(name = "Trainer workload", description = "Monthly training minutes of trainers")
@ApiResponse(responseCode = "400", description = "Invalid request")
@ApiResponse(responseCode = "401", description = "Missing or invalid Bearer token")
@ApiResponse(responseCode = "403", description = "Not allowed for this caller")
public class WorkloadController {
    private static final String OWNER_OR_SERVICE = "hasRole('SERVICE') or #username == authentication.name";

    private final TrainerWorkloadService service;

    public WorkloadController(TrainerWorkloadService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasRole('SERVICE')")
    @Operation(summary = "Find trainers by first and last name",
            description = "Service only. Uses the compound index on trainer first and last name.")
    @ApiResponse(responseCode = "200", description = "Matching trainers, empty when there are none")
    public List<TrainerWorkloadResponse> findByName(@RequestParam @NotBlank String firstName,
            @RequestParam @NotBlank String lastName) {
        return service.findByName(firstName, lastName);
    }

    @GetMapping("/{username}")
    @PreAuthorize(OWNER_OR_SERVICE)
    @Operation(summary = "Get the monthly summary of a trainer")
    @ApiResponse(responseCode = "200", description = "Years and months with their training minutes")
    @ApiResponse(responseCode = "404", description = "No trainings recorded for the trainer")
    public TrainerWorkloadResponse getWorkload(@PathVariable String username) {
        return service.getWorkload(username);
    }

    @GetMapping("/{username}/years/{year}/months/{month}")
    @PreAuthorize(OWNER_OR_SERVICE)
    @Operation(summary = "Get the training minutes of a trainer in one month")
    @ApiResponse(responseCode = "200", description = "Minutes in the month, 0 if there were none")
    @ApiResponse(responseCode = "404", description = "No trainings recorded for the trainer")
    public MonthlyWorkloadResponse getMonthlyWorkload(@PathVariable String username,
            @PathVariable @Min(2000) @Max(2100) int year,
            @PathVariable @Min(1) @Max(12) int month) {
        return service.getMonthlyWorkload(username, year, month);
    }
}
