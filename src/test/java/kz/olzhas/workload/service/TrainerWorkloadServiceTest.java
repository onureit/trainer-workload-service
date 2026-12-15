package kz.olzhas.workload.service;

import kz.olzhas.workload.messaging.ActionType;
import kz.olzhas.workload.messaging.TrainerWorkloadMessage;
import kz.olzhas.workload.model.TrainerWorkload;
import kz.olzhas.workload.repository.TrainerWorkloadRepository;
import kz.olzhas.workload.web.dto.TrainerWorkloadResponse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrainerWorkloadServiceTest {
    private static final String USERNAME = "Jane.Doe";
    private static final LocalDate DATE = LocalDate.of(2026, 12, 20);

    @Mock
    private TrainerWorkloadRepository repository;

    private TrainerWorkloadService service() {
        return new TrainerWorkloadService(repository);
    }

    @Test
    void newTrainerGetsADocumentWithTheYearAndMonthOfTheTraining() {
        when(repository.findByUsername(USERNAME)).thenReturn(Optional.empty());

        service().process(event(ActionType.ADD, 60, true));

        TrainerWorkload saved = saved();
        assertThat(saved.getUsername()).isEqualTo(USERNAME);
        assertThat(saved.getFirstName()).isEqualTo("Jane");
        assertThat(saved.getLastName()).isEqualTo("Doe");
        assertThat(saved.isActive()).isTrue();
        assertThat(saved.getYears()).singleElement().satisfies(year -> {
            assertThat(year.getYear()).isEqualTo(2026);
            assertThat(year.getMonths()).singleElement().satisfies(month -> {
                assertThat(month.getMonth()).isEqualTo(12);
                assertThat(month.getTrainingSummaryDuration()).isEqualTo(60);
            });
        });
    }

    @Test
    void existingMonthIsIncreasedByTheTrainingDuration() {
        TrainerWorkload existing = workload();
        existing.addTraining(DATE.withDayOfMonth(1), 45);
        when(repository.findByUsername(USERNAME)).thenReturn(Optional.of(existing));

        service().process(event(ActionType.ADD, 30, true));

        assertThat(saved().getMonthlyDuration(2026, 12)).isEqualTo(75);
    }

    @Test
    void missingMonthOfAnExistingTrainerIsAdded() {
        TrainerWorkload existing = workload();
        existing.addTraining(LocalDate.of(2026, 11, 3), 40);
        when(repository.findByUsername(USERNAME)).thenReturn(Optional.of(existing));

        service().process(event(ActionType.ADD, 30, true));

        TrainerWorkload saved = saved();
        assertThat(saved.getMonthlyDuration(2026, 11)).isEqualTo(40);
        assertThat(saved.getMonthlyDuration(2026, 12)).isEqualTo(30);
    }

    @Test
    void profileIsUpdatedFromTheLatestEvent() {
        when(repository.findByUsername(USERNAME)).thenReturn(Optional.of(workload()));

        service().process(new TrainerWorkloadMessage(USERNAME, "Janet", "Dough", false, DATE, 10, ActionType.ADD));

        TrainerWorkload saved = saved();
        assertThat(saved.getFirstName()).isEqualTo("Janet");
        assertThat(saved.getLastName()).isEqualTo("Dough");
        assertThat(saved.isActive()).isFalse();
    }

    @Test
    void deleteSubtractsTheTrainingDuration() {
        TrainerWorkload existing = workload();
        existing.addTraining(DATE, 90);
        when(repository.findByUsername(USERNAME)).thenReturn(Optional.of(existing));

        service().process(event(ActionType.DELETE, 60, true));

        assertThat(saved().getMonthlyDuration(2026, 12)).isEqualTo(30);
    }

    @Test
    void deleteOfMoreThanRecordedRemovesWhatWasRecorded() {
        TrainerWorkload existing = workload();
        existing.addTraining(DATE, 20);
        when(repository.findByUsername(USERNAME)).thenReturn(Optional.of(existing));

        service().process(event(ActionType.DELETE, 60, true));

        assertThat(saved().getYears()).isEmpty();
    }

    @Test
    void deleteForAnUnknownTrainerCreatesNoDocument() {
        when(repository.findByUsername(USERNAME)).thenReturn(Optional.empty());

        service().process(event(ActionType.DELETE, 60, true));

        verify(repository, never()).save(any());
    }

    @Test
    void workloadIsReadByUsername() {
        TrainerWorkload existing = workload();
        existing.addTraining(DATE, 45);
        when(repository.findByUsername(USERNAME)).thenReturn(Optional.of(existing));

        assertThat(service().getWorkload(USERNAME).trainerUsername()).isEqualTo(USERNAME);
        assertThat(service().getMonthlyWorkload(USERNAME, 2026, 12).trainingSummaryDuration()).isEqualTo(45);
        assertThat(service().getMonthlyWorkload(USERNAME, 2026, 11).trainingSummaryDuration()).isZero();
    }

    @Test
    void unknownTrainerIsNotFound() {
        when(repository.findByUsername("Nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().getWorkload("Nobody"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("No workload recorded for trainer Nobody.");
        assertThatThrownBy(() -> service().getMonthlyWorkload("Nobody", 2026, 12))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void trainersAreFoundByFirstAndLastName() {
        when(repository.findByFirstNameAndLastName("Jane", "Doe")).thenReturn(List.of(workload()));

        assertThat(service().findByName("Jane", "Doe"))
                .extracting(TrainerWorkloadResponse::trainerUsername)
                .containsExactly(USERNAME);
    }

    private TrainerWorkload saved() {
        ArgumentCaptor<TrainerWorkload> saved = ArgumentCaptor.forClass(TrainerWorkload.class);
        verify(repository).save(saved.capture());

        return saved.getValue();
    }

    private static TrainerWorkload workload() {
        return new TrainerWorkload(USERNAME, "Jane", "Doe", true);
    }

    private static TrainerWorkloadMessage event(ActionType action, int minutes, boolean active) {
        return new TrainerWorkloadMessage(USERNAME, "Jane", "Doe", active, DATE, minutes, action);
    }
}
