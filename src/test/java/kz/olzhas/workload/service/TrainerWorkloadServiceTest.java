package kz.olzhas.workload.service;

import kz.olzhas.workload.repository.TrainerWorkloadRepository;
import kz.olzhas.workload.messaging.ActionType;
import kz.olzhas.workload.messaging.TrainerWorkloadMessage;
import kz.olzhas.workload.web.dto.TrainerWorkloadResponse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrainerWorkloadServiceTest {
    private static final LocalDate DATE = LocalDate.of(2026, 12, 20);

    private TrainerWorkloadService service;

    @BeforeEach
    void setUp() {
        service = new TrainerWorkloadService(new TrainerWorkloadRepository());
    }

    @Test
    void addCreatesTheTrainerAndSumsTheMonth() {
        service.process(request(ActionType.ADD, 60, true));
        service.process(request(ActionType.ADD, 30, true));

        TrainerWorkloadResponse workload = service.getWorkload("Jane.Doe");
        assertThat(workload.trainerFirstName()).isEqualTo("Jane");
        assertThat(workload.trainerStatus()).isTrue();
        assertThat(workload.years()).singleElement().satisfies(year -> {
            assertThat(year.year()).isEqualTo(2026);
            assertThat(year.months()).singleElement().satisfies(month -> {
                assertThat(month.month()).isEqualTo(12);
                assertThat(month.trainingSummaryDuration()).isEqualTo(90);
            });
        });
    }

    @Test
    void deleteSubtractsAndUpdatesTheStatus() {
        service.process(request(ActionType.ADD, 60, true));
        service.process(request(ActionType.DELETE, 60, false));

        assertThat(service.getMonthlyWorkload("Jane.Doe", 2026, 12).trainingSummaryDuration()).isZero();
        assertThat(service.getWorkload("Jane.Doe").trainerStatus()).isFalse();
    }

    @Test
    void deleteOfAnUnrecordedTrainingIsIgnored() {
        service.process(request(ActionType.DELETE, 60, true));

        assertThat(service.getMonthlyWorkload("Jane.Doe", 2026, 12).trainingSummaryDuration()).isZero();
    }

    @Test
    void monthlyWorkloadReturnsTheMinutesOfThatMonth() {
        service.process(request(ActionType.ADD, 45, true));

        assertThat(service.getMonthlyWorkload("Jane.Doe", 2026, 12).trainingSummaryDuration()).isEqualTo(45);
        assertThat(service.getMonthlyWorkload("Jane.Doe", 2026, 11).trainingSummaryDuration()).isZero();
    }

    @Test
    void unknownTrainerIsNotFound() {
        assertThatThrownBy(() -> service.getWorkload("Nobody"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("No workload recorded for trainer Nobody.");
        assertThatThrownBy(() -> service.getMonthlyWorkload("Nobody", 2026, 12))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static TrainerWorkloadMessage request(ActionType action, int minutes, boolean active) {
        return new TrainerWorkloadMessage("Jane.Doe", "Jane", "Doe", active, DATE, minutes, action);
    }
}
