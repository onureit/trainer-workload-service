package kz.olzhas.workload.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.data.annotation.PersistenceCreator;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * Total training minutes of a trainer in one month.
 */
public class MonthSummary {
    @Min(1)
    @Max(12)
    @Field(TrainerWorkload.MONTH)
    private final int month;

    @Min(0)
    @Field(TrainerWorkload.TRAININGS_SUMMARY_DURATION)
    private int trainingSummaryDuration;

    public MonthSummary(int month) {
        this(month, 0);
    }

    @PersistenceCreator
    MonthSummary(int month, int trainingSummaryDuration) {
        this.month = month;
        this.trainingSummaryDuration = trainingSummaryDuration;
    }

    public int getMonth() {
        return month;
    }

    public int getTrainingSummaryDuration() {
        return trainingSummaryDuration;
    }

    void add(int minutes) {
        trainingSummaryDuration += minutes;
    }

    int subtract(int minutes) {
        int removed = Math.min(minutes, trainingSummaryDuration);
        trainingSummaryDuration -= removed;

        return removed;
    }
}
