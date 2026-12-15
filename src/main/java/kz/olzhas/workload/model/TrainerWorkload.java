package kz.olzhas.workload.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class TrainerWorkload {
    private final String username;
    private String firstName;
    private String lastName;
    private boolean active;
    private final List<YearSummary> years = new ArrayList<>();

    public TrainerWorkload(String username, String firstName, String lastName, boolean active) {
        this.username = username;
        updateProfile(firstName, lastName, active);
    }

    public final void updateProfile(String firstName, String lastName, boolean active) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.active = active;
    }

    public void addTraining(LocalDate date, int minutes) {
        getOrCreateYear(date.getYear()).getOrCreateMonth(date.getMonthValue()).add(minutes);
    }

    public int removeTraining(LocalDate date, int minutes) {
        Optional<YearSummary> year = findYear(date.getYear());
        Optional<MonthSummary> month = year.flatMap(found -> found.findMonth(date.getMonthValue()));
        if (month.isEmpty()) {
            return 0;
        }
        int removed = month.get().subtract(minutes);
        year.get().removeEmptyMonths();
        if (year.get().isEmpty()) {
            years.remove(year.get());
        }

        return removed;
    }

    public int getMonthlyDuration(int year, int month) {
        return findYear(year)
                .flatMap(found -> found.findMonth(month))
                .map(MonthSummary::getTrainingSummaryDuration)
                .orElse(0);
    }

    public Optional<YearSummary> findYear(int year) {
        return years.stream().filter(summary -> summary.getYear() == year).findFirst();
    }

    private YearSummary getOrCreateYear(int year) {
        return findYear(year).orElseGet(() -> {
            YearSummary created = new YearSummary(year);
            years.add(created);
            years.sort(Comparator.comparingInt(YearSummary::getYear));

            return created;
        });
    }

    public String getUsername() {
        return username;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public boolean isActive() {
        return active;
    }

    public List<YearSummary> getYears() {
        return Collections.unmodifiableList(years);
    }
}
