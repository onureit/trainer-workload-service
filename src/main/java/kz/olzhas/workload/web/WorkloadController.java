package kz.olzhas.workload.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import kz.olzhas.workload.service.TrainerWorkloadService;
import kz.olzhas.workload.web.dto.MonthlyWorkloadResponse;
import kz.olzhas.workload.web.dto.TrainerWorkloadRequest;
import kz.olzhas.workload.web.dto.TrainerWorkloadResponse;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

    @PostMapping
    @Operation(summary = "Add or remove a training of a trainer",
            description = "Called by the Gym CRM service with a service token when a training is added (ADD) "
                    + "or deleted together with its trainee (DELETE).")
    @ApiResponse(responseCode = "200", description = "Workload updated")
    public ResponseEntity<Void> update(@Valid @RequestBody TrainerWorkloadRequest request) {
        service.process(request);

        return ResponseEntity.ok().build();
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
