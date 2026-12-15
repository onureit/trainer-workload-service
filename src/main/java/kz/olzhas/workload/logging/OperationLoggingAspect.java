package kz.olzhas.workload.logging;

import kz.olzhas.workload.repository.TrainerWorkloadRepository;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * Operation level of logging: every service and repository call inside a transaction is logged with its own
 * operation name and duration, next to the transaction id that the transaction level put in the MDC.
 */
@Aspect
@Component
public class OperationLoggingAspect {
    public static final String MDC_KEY = "operation";
    private static final Logger LOGGER = LoggerFactory.getLogger(OperationLoggingAspect.class);

    @Around("execution(public * kz.olzhas.workload.service.TrainerWorkloadService.*(..))"
            + " || this(kz.olzhas.workload.repository.TrainerWorkloadRepository)")
    public Object logOperation(ProceedingJoinPoint joinPoint) throws Throwable {
        String operation = owner(joinPoint) + "." + joinPoint.getSignature().getName();
        String parent = MDC.get(MDC_KEY);
        MDC.put(MDC_KEY, operation);
        long start = System.nanoTime();
        LOGGER.debug("Operation {} started", operation);
        try {
            Object result = joinPoint.proceed();
            LOGGER.info("Operation {} completed in {} ms", operation, elapsedMs(start));

            return result;
        } catch (Throwable error) {
            LOGGER.warn("Operation {} failed after {} ms: {}", operation, elapsedMs(start),
                    error.getClass().getSimpleName());
            throw error;
        } finally {
            restore(parent);
        }
    }

    /** Inherited repository methods such as save are reported under the repository, not CrudRepository. */
    private static String owner(ProceedingJoinPoint joinPoint) {
        return joinPoint.getThis() instanceof TrainerWorkloadRepository
                ? TrainerWorkloadRepository.class.getSimpleName()
                : joinPoint.getSignature().getDeclaringType().getSimpleName();
    }

    private static long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }

    private static void restore(String parent) {
        if (parent == null) {
            MDC.remove(MDC_KEY);
        } else {
            MDC.put(MDC_KEY, parent);
        }
    }
}
