package kz.olzhas.workload.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class YearSummary {
    private final int year;
    private final List<MonthSummary> months = new ArrayList<>();

    public YearSummary(int year) {
        this.year = year;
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
