package kz.olzhas.workload.messaging;

/**
 * Kafka header names shared with Gym CRM; both sides must use the same values.
 */
public final class WorkloadMessageHeaders {
    public static final String TRANSACTION_ID = "transactionId";

    private WorkloadMessageHeaders() {
    }
}
