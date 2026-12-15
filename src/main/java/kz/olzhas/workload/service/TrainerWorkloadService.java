package kz.olzhas.workload.service;

import kz.olzhas.workload.messaging.ActionType;
import kz.olzhas.workload.messaging.TrainerWorkloadMessage;
import kz.olzhas.workload.model.TrainerWorkload;
import kz.olzhas.workload.repository.TrainerWorkloadRepository;
import kz.olzhas.workload.web.dto.MonthlyWorkloadResponse;
import kz.olzhas.workload.web.dto.TrainerWorkloadResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class TrainerWorkloadService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TrainerWorkloadService.class);

    private final TrainerWorkloadRepository repository;

    public TrainerWorkloadService(TrainerWorkloadRepository repository) {
        this.repository = repository;
    }

    /**
     * Applies a training event to the trainer's document: the document is looked up by username, created with
     * the year and month of the training when it does not exist yet, the month's summary duration is increased
     * (ADD) or decreased (DELETE) by the training duration, and the document is saved.
     */
    public void process(TrainerWorkloadMessage event) {
        Optional<TrainerWorkload> existing = repository.findByUsername(event.trainerUsername());
        if (existing.isEmpty() && event.actionType() == ActionType.DELETE) {
            LOGGER.warn("Ignored DELETE of {} minutes on {}: trainer {} has no workload document",
                    event.trainingDuration(), event.trainingDate(), event.trainerUsername());
            return;
        }
        TrainerWorkload workload = existing.orElseGet(() -> create(event));
        workload.updateProfile(event.trainerFirstName(), event.trainerLastName(), event.isActive());
        if (event.actionType() == ActionType.ADD) {
            add(workload, event);
        } else {
            remove(workload, event);
        }
        repository.save(workload);
    }

    public TrainerWorkloadResponse getWorkload(String username) {
        return TrainerWorkloadResponse.from(find(username));
    }

    public MonthlyWorkloadResponse getMonthlyWorkload(String username, int year, int month) {
        return new MonthlyWorkloadResponse(username, year, month, find(username).getMonthlyDuration(year, month));
    }

    public List<TrainerWorkloadResponse> findByName(String firstName, String lastName) {
        List<TrainerWorkloadResponse> found = repository.findByFirstNameAndLastName(firstName, lastName).stream()
                .map(TrainerWorkloadResponse::from)
                .toList();
        LOGGER.debug("Found {} trainers named {} {}", found.size(), firstName, lastName);

        return found;
    }

    private static TrainerWorkload create(TrainerWorkloadMessage event) {
        LOGGER.info("Creating workload document of trainer {}", event.trainerUsername());

        return new TrainerWorkload(event.trainerUsername(), event.trainerFirstName(), event.trainerLastName(),
                event.isActive());
    }

    private static void add(TrainerWorkload workload, TrainerWorkloadMessage event) {
        workload.addTraining(event.trainingDate(), event.trainingDuration());
        LOGGER.info("Added {} minutes on {} to trainer {}; month total is {}", event.trainingDuration(),
                event.trainingDate(), event.trainerUsername(), monthTotal(workload, event));
    }

    private static void remove(TrainerWorkload workload, TrainerWorkloadMessage event) {
        int removed = workload.removeTraining(event.trainingDate(), event.trainingDuration());
        if (removed < event.trainingDuration()) {
            LOGGER.warn("Trainer {} had only {} of {} minutes recorded for {}; removed what was recorded",
                    event.trainerUsername(), removed, event.trainingDuration(), event.trainingDate());
        } else {
            LOGGER.info("Removed {} minutes on {} from trainer {}; month total is {}", removed,
                    event.trainingDate(), event.trainerUsername(), monthTotal(workload, event));
        }
    }

    private static int monthTotal(TrainerWorkload workload, TrainerWorkloadMessage event) {
        return workload.getMonthlyDuration(event.trainingDate().getYear(), event.trainingDate().getMonthValue());
    }

    private TrainerWorkload find(String username) {
        return repository.findByUsername(username).orElseThrow(() -> {
            LOGGER.warn("No workload recorded for trainer {}", username);

            return new ResourceNotFoundException("No workload recorded for trainer " + username + ".");
        });
    }
}
