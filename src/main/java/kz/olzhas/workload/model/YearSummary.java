package kz.olzhas.workload.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import org.springframework.data.annotation.PersistenceCreator;
import org.springframework.data.mongodb.core.mapping.Field;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Months of one year in which a trainer had trainings.
 */
public class YearSummary {
    @Min(2000)
    @Field(TrainerWorkload.YEAR)
    private final int year;

    @NotNull
    @Valid
    @Field(TrainerWorkload.MONTHS)
    private final List<MonthSummary> months;

    public YearSummary(int year) {
        this(year, new ArrayList<>());
    }

    @PersistenceCreator
    YearSummary(int year, List<MonthSummary> months) {
        this.year = year;
        this.months = months == null ? new ArrayList<>() : new ArrayList<>(months);
    }

    public int getYear() {
        return year;
    }

    public List<MonthSummary> getMonths() {
        return Collections.unmodifiableList(months);
    }

    public Optional<MonthSummary> findMonth(int month) {
        return months.stream().filter(summary -> summary.getMonth() == month).findFirst();
    }

    MonthSummary getOrCreateMonth(int month) {
        return findMonth(month).orElseGet(() -> {
            MonthSummary created = new MonthSummary(month);
            months.add(created);
            months.sort(Comparator.comparingInt(MonthSummary::getMonth));

            return created;
        });
    }

    void removeEmptyMonths() {
        months.removeIf(summary -> summary.getTrainingSummaryDuration() == 0);
    }

    boolean isEmpty() {
        return months.isEmpty();
    }
}
