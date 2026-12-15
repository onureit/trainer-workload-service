package kz.olzhas.workload.messaging;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import kz.olzhas.workload.service.TrainerWorkloadService;
import kz.olzhas.workload.web.filter.TransactionIdFilter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class WorkloadMessageListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(WorkloadMessageListener.class);

    private final TrainerWorkloadService service;
    private final Validator validator;

    public WorkloadMessageListener(TrainerWorkloadService service, Validator validator) {
        this.service = service;
        this.validator = validator;
    }

    /**
     * Invalid messages are logged and skipped, as retrying cannot fix them. Any other failure propagates to the
     * error handler, which retries the record with back-off.
     */
    @KafkaListener(topics = "${workload.messaging.topic}")
    public void onMessage(@Payload TrainerWorkloadMessage message,
            @Header(name = WorkloadMessageHeaders.TRANSACTION_ID, required = false) byte[] transactionId) {
        MDC.put(TransactionIdFilter.MDC_KEY, transactionId == null
                ? UUID.randomUUID().toString()
                : new String(transactionId, StandardCharsets.UTF_8));
        try {
            LOGGER.debug("Received {} workload message of trainer {}", message.actionType(),
                    message.trainerUsername());
            String violations = violations(message);
            if (violations.isEmpty()) {
                service.process(message);
            } else {
                LOGGER.warn("Discarded invalid workload message of trainer {}: {}", message.trainerUsername(),
                        violations);
            }
        } finally {
            MDC.remove(TransactionIdFilter.MDC_KEY);
        }
    }

    private String violations(TrainerWorkloadMessage message) {
        Set<ConstraintViolation<TrainerWorkloadMessage>> violations = validator.validate(message);

        return violations.stream()
                .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
                .sorted()
                .collect(Collectors.joining("; "));
    }
}
