package kz.olzhas.workload.logging;

import kz.olzhas.workload.messaging.ActionType;
import kz.olzhas.workload.messaging.TrainerWorkloadMessage;
import kz.olzhas.workload.repository.TrainerWorkloadRepository;
import kz.olzhas.workload.service.ResourceNotFoundException;
import kz.olzhas.workload.service.TrainerWorkloadService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OperationLoggingAspectTest {
    @Mock
    private TrainerWorkloadRepository repository;
    private TrainerWorkloadService service;

    @BeforeEach
    void setUp() {
        AspectJProxyFactory factory = new AspectJProxyFactory(new TrainerWorkloadService(repository));
        factory.setProxyTargetClass(true);
        factory.addAspect(new OperationLoggingAspect());
        service = factory.getProxy();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void operationNameIsInTheMdcWhileTheOperationRuns() {
        AtomicReference<String> operation = new AtomicReference<>();
        when(repository.findByUsername("Jane.Doe")).thenAnswer(invocation -> {
            operation.set(MDC.get(OperationLoggingAspect.MDC_KEY));
            return Optional.empty();
        });

        service.process(new TrainerWorkloadMessage("Jane.Doe", "Jane", "Doe", true, LocalDate.of(2026, 12, 20), 30,
                ActionType.DELETE));

        assertThat(operation).hasValue("TrainerWorkloadService.process");
        assertThat(MDC.get(OperationLoggingAspect.MDC_KEY)).isNull();
    }

    @Test
    void inheritedRepositoryMethodsAreNamedAfterTheRepository() {
        AspectJProxyFactory factory = new AspectJProxyFactory(repository);
        factory.addInterface(TrainerWorkloadRepository.class);
        factory.addAspect(new OperationLoggingAspect());
        TrainerWorkloadRepository proxy = factory.getProxy();
        AtomicReference<String> operation = new AtomicReference<>();
        when(repository.count()).thenAnswer(invocation -> {
            operation.set(MDC.get(OperationLoggingAspect.MDC_KEY));
            return 0L;
        });

        proxy.count();

        assertThat(operation).hasValue("TrainerWorkloadRepository.count");
    }

    @Test
    void failedOperationIsRethrownAndTheParentOperationRestored() {
        MDC.put(OperationLoggingAspect.MDC_KEY, "parent");
        when(repository.findByUsername("Nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getWorkload("Nobody")).isInstanceOf(ResourceNotFoundException.class);
        assertThat(MDC.get(OperationLoggingAspect.MDC_KEY)).isEqualTo("parent");
    }
}
