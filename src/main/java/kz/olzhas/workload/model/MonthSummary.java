package kz.olzhas.workload.model;

public class MonthSummary {
    private final int month;
    private int trainingSummaryDuration;

    public MonthSummary(int month) {
        this.month = month;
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
