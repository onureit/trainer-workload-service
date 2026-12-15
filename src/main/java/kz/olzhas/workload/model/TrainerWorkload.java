package kz.olzhas.workload.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.PersistenceCreator;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Trainer's training summary: trainer profile and the total training minutes per year and month.
 */
@Document(collection = TrainerWorkload.COLLECTION)
@CompoundIndex(name = TrainerWorkload.NAME_INDEX, def = "{'" + TrainerWorkload.FIRST_NAME + "': 1, '"
        + TrainerWorkload.LAST_NAME + "': 1}")
public class TrainerWorkload {
    public static final String COLLECTION = "trainer_workloads";
    public static final String USERNAME_INDEX = "trainer_username_unique";
    public static final String NAME_INDEX = "trainer_first_name_last_name";
    public static final String USERNAME = "trainerUsername";
    public static final String FIRST_NAME = "trainerFirstName";
    public static final String LAST_NAME = "trainerLastName";
    public static final String STATUS = "trainerStatus";
    public static final String YEARS = "years";
    public static final String YEAR = "year";
    public static final String MONTHS = "months";
    public static final String MONTH = "month";
    public static final String TRAININGS_SUMMARY_DURATION = "trainingsSummaryDuration";

    @Id
    private String id;

    @Version
    private Long version;

    @NotBlank
    @Indexed(name = USERNAME_INDEX, unique = true)
    @Field(USERNAME)
    private final String username;

    @NotBlank
    @Field(FIRST_NAME)
    private String firstName;

    @NotBlank
    @Field(LAST_NAME)
    private String lastName;

    @NotNull
    @Field(STATUS)
    private Boolean active;

    @NotNull
    @Valid
    @Field(YEARS)
    private final List<YearSummary> years;

    public TrainerWorkload(String username, String firstName, String lastName, boolean active) {
        this(null, null, username, firstName, lastName, active, new ArrayList<>());
    }

    @PersistenceCreator
    TrainerWorkload(String id, Long version, String username, String firstName, String lastName, Boolean active,
            List<YearSummary> years) {
        this.id = id;
        this.version = version;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.active = active;
        this.years = years == null ? new ArrayList<>() : new ArrayList<>(years);
    }

    public final void updateProfile(String firstName, String lastName, boolean active) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.active = active;
    }

    /**
     * Adds the training minutes to the month of the date, creating the year and month entries when missing.
     */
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

    public String getId() {
        return id;
    }

    public Long getVersion() {
        return version;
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
        return Boolean.TRUE.equals(active);
    }

    public List<YearSummary> getYears() {
        return Collections.unmodifiableList(years);
    }
}
