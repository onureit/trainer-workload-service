package kz.olzhas.workload.messaging;

import jakarta.validation.Configuration;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import kz.olzhas.workload.config.EnglishMessageInterpolator;
import kz.olzhas.workload.service.TrainerWorkloadService;
import kz.olzhas.workload.web.filter.TransactionIdFilter;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class WorkloadMessageListenerTest {
    private static final ValidatorFactory VALIDATION = englishValidation();
    private static final TrainerWorkloadMessage VALID = new TrainerWorkloadMessage("Jane.Doe", "Jane", "Doe",
            true, LocalDate.of(2026, 12, 20), 60, ActionType.ADD);

    @Mock
    private TrainerWorkloadService service;
    private WorkloadMessageListener listener;

    @BeforeEach
    void setUp() {
        Validator validator = VALIDATION.getValidator();
        listener = new WorkloadMessageListener(service, validator);
    }

    @AfterAll
    static void closeValidation() {
        VALIDATION.close();
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static ValidatorFactory englishValidation() {
        Configuration<?> configuration = Validation.byDefaultProvider().configure();

        return configuration.messageInterpolator(
                new EnglishMessageInterpolator(configuration.getDefaultMessageInterpolator())).buildValidatorFactory();
    }

    @Test
    void validMessageIsProcessedUnderTheSendersTransactionId() {
        AtomicReference<String> transactionId = new AtomicReference<>();
        doAnswer(invocation -> {
            transactionId.set(MDC.get(TransactionIdFilter.MDC_KEY));
            return null;
        }).when(service).process(VALID);

        listener.onMessage(VALID, bytes("tx-1"));

        verify(service).process(VALID);
        assertThat(transactionId).hasValue("tx-1");
        assertThat(MDC.get(TransactionIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void messageWithoutTransactionIdGetsANewOne() {
        AtomicReference<String> transactionId = new AtomicReference<>();
        doAnswer(invocation -> {
            transactionId.set(MDC.get(TransactionIdFilter.MDC_KEY));
            return null;
        }).when(service).process(VALID);

        listener.onMessage(VALID, null);

        assertThat(transactionId.get()).isNotBlank();
    }

    @Test
    void messageWithMissingFieldsIsDiscarded() {
        TrainerWorkloadMessage invalid = new TrainerWorkloadMessage(" ", "Jane", "Doe", null,
                LocalDate.of(2026, 12, 20), 0, ActionType.ADD);

        listener.onMessage(invalid, bytes("tx-2"));

        verify(service, never()).process(any());
        assertThat(MDC.get(TransactionIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void processingFailuresPropagateSoTheMessageIsRedelivered() {
        doThrow(new IllegalStateException("storage unavailable")).when(service).process(VALID);

        assertThatThrownBy(() -> listener.onMessage(VALID, bytes("tx-3")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(MDC.get(TransactionIdFilter.MDC_KEY)).isNull();
    }
}
