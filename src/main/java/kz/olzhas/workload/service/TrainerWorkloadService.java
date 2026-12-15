package kz.olzhas.workload.service;

import kz.olzhas.workload.model.TrainerWorkload;
import kz.olzhas.workload.repository.TrainerWorkloadRepository;
import kz.olzhas.workload.messaging.ActionType;
import kz.olzhas.workload.web.dto.MonthlyWorkloadResponse;
import kz.olzhas.workload.messaging.TrainerWorkloadMessage;
import kz.olzhas.workload.web.dto.TrainerWorkloadResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TrainerWorkloadService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TrainerWorkloadService.class);

    private final TrainerWorkloadRepository repository;

    public TrainerWorkloadService(TrainerWorkloadRepository repository) {
        this.repository = repository;
    }

    public synchronized void process(TrainerWorkloadMessage request) {
        TrainerWorkload workload = repository.findByUsername(request.trainerUsername())
                .orElseGet(() -> new TrainerWorkload(request.trainerUsername(),
                        request.trainerFirstName(), request.trainerLastName(), request.isActive()));
        workload.updateProfile(request.trainerFirstName(), request.trainerLastName(), request.isActive());

        if (request.actionType() == ActionType.ADD) {
            workload.addTraining(request.trainingDate(), request.trainingDuration());
            LOGGER.info("Added {} minutes on {} to trainer {}", request.trainingDuration(),
                    request.trainingDate(), request.trainerUsername());
        } else {
            int removed = workload.removeTraining(request.trainingDate(), request.trainingDuration());
            if (removed < request.trainingDuration()) {
                LOGGER.warn("Trainer {} had only {} of {} minutes recorded for {}; removed what was recorded",
                        request.trainerUsername(), removed, request.trainingDuration(), request.trainingDate());
            } else {
                LOGGER.info("Removed {} minutes on {} from trainer {}", removed,
                        request.trainingDate(), request.trainerUsername());
            }
        }
        repository.save(workload);
    }

    public synchronized TrainerWorkloadResponse getWorkload(String username) {
        return TrainerWorkloadResponse.from(find(username));
    }

    public synchronized MonthlyWorkloadResponse getMonthlyWorkload(String username, int year, int month) {
        return new MonthlyWorkloadResponse(username, year, month,
                find(username).getMonthlyDuration(year, month));
    }

    private TrainerWorkload find(String username) {
        return repository.findByUsername(username).orElseThrow(() -> {
            LOGGER.warn("No workload recorded for trainer {}", username);

            return new ResourceNotFoundException("No workload recorded for trainer " + username + ".");
        });
    }
}
