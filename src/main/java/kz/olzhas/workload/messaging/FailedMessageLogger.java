package kz.olzhas.workload.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.RetryListener;
import org.springframework.stereotype.Component;

/**
 * Logs each failed attempt and the records that are skipped once retries are used up (or right away for
 * records that can never succeed, such as JSON that cannot be read).
 */
@Component
public class FailedMessageLogger implements ConsumerRecordRecoverer, RetryListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(FailedMessageLogger.class);

    @Override
    public void failedDelivery(ConsumerRecord<?, ?> record, Exception error, int attempt) {
        LOGGER.warn("Attempt {} to process workload record {} of trainer {} failed: {}", attempt,
                position(record), record.key(), describe(error));
    }

    @Override
    public void accept(ConsumerRecord<?, ?> record, Exception error) {
        LOGGER.error("Skipped workload record {} of trainer {}: {}", position(record), record.key(),
                describe(error));
    }

    private static String position(ConsumerRecord<?, ?> record) {
        return record.topic() + "-" + record.partition() + "@" + record.offset();
    }

    private static String describe(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }

        return cause.getClass().getSimpleName() + " - " + cause.getMessage();
    }
}
