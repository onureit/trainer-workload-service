package kz.olzhas.workload.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TrainerWorkloadTest {
    private TrainerWorkload workload;

    @BeforeEach
    void setUp() {
        workload = new TrainerWorkload("Jane.Doe", "Jane", "Doe", true);
    }

    @Test
    void trainingsAreSummedPerMonth() {
        workload.addTraining(LocalDate.of(2026, 12, 1), 60);
        workload.addTraining(LocalDate.of(2026, 12, 20), 45);
        workload.addTraining(LocalDate.of(2026, 11, 5), 30);

        assertThat(workload.getMonthlyDuration(2026, 12)).isEqualTo(105);
        assertThat(workload.getMonthlyDuration(2026, 11)).isEqualTo(30);
        assertThat(workload.getMonthlyDuration(2026, 1)).isZero();
        assertThat(workload.getMonthlyDuration(2020, 1)).isZero();
    }

    @Test
    void yearsAndMonthsAreKeptInOrder() {
        workload.addTraining(LocalDate.of(2027, 3, 1), 10);
        workload.addTraining(LocalDate.of(2026, 12, 1), 10);
        workload.addTraining(LocalDate.of(2026, 2, 1), 10);

        assertThat(workload.getYears()).extracting(YearSummary::getYear).containsExactly(2026, 2027);
        assertThat(workload.getYears().get(0).getMonths()).extracting(MonthSummary::getMonth)
                .containsExactly(2, 12);
    }

    @Test
    void removingATrainingSubtractsItsMinutes() {
        workload.addTraining(LocalDate.of(2026, 12, 1), 60);
        workload.addTraining(LocalDate.of(2026, 12, 2), 40);

        assertThat(workload.removeTraining(LocalDate.of(2026, 12, 1), 60)).isEqualTo(60);
        assertThat(workload.getMonthlyDuration(2026, 12)).isEqualTo(40);
    }

    @Test
    void emptyMonthsAndYearsAreRemoved() {
        workload.addTraining(LocalDate.of(2026, 12, 1), 60);

        workload.removeTraining(LocalDate.of(2026, 12, 1), 60);

        assertThat(workload.getYears()).isEmpty();
    }

    @Test
    void removingMoreThanRecordedNeverGoesBelowZero() {
        workload.addTraining(LocalDate.of(2026, 12, 1), 30);

        assertThat(workload.removeTraining(LocalDate.of(2026, 12, 1), 60)).isEqualTo(30);
        assertThat(workload.getMonthlyDuration(2026, 12)).isZero();
    }

    @Test
    void removingFromAnUnknownMonthChangesNothing() {
        workload.addTraining(LocalDate.of(2026, 12, 1), 30);

        assertThat(workload.removeTraining(LocalDate.of(2026, 11, 1), 30)).isZero();
        assertThat(workload.removeTraining(LocalDate.of(2025, 12, 1), 30)).isZero();
        assertThat(workload.getMonthlyDuration(2026, 12)).isEqualTo(30);
    }

    @Test
    void profileCanBeUpdated() {
        workload.updateProfile("Janet", "Dough", false);

        assertThat(List.of(workload.getUsername(), workload.getFirstName(), workload.getLastName()))
                .containsExactly("Jane.Doe", "Janet", "Dough");
        assertThat(workload.isActive()).isFalse();
    }
}
