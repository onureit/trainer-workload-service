package kz.olzhas.workload.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.listener.ListenerExecutionFailedException;

import static org.assertj.core.api.Assertions.assertThatCode;

class FailedMessageLoggerTest {
    private final FailedMessageLogger logger = new FailedMessageLogger();
    private final ConsumerRecord<String, String> record = new ConsumerRecord<>("trainer-workload", 2, 15L,
            "Jane.Doe", "{}");
    private final Exception failure = new ListenerExecutionFailedException("Listener failed",
            new IllegalStateException("storage unavailable"));

    @Test
    void failedAttemptsAreLoggedWithoutBeingRethrown() {
        assertThatCode(() -> logger.failedDelivery(record, failure, 1)).doesNotThrowAnyException();
    }

    @Test
    void skippedRecordsAreLoggedWithoutBeingRethrown() {
        assertThatCode(() -> logger.accept(record, new IllegalArgumentException("bad json")))
                .doesNotThrowAnyException();
    }
}
