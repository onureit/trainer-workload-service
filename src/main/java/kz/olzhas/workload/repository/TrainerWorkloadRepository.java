package kz.olzhas.workload.repository;

import kz.olzhas.workload.model.TrainerWorkload;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

/**
 * Search by trainer username uses the unique index on {@code trainerUsername}; {@link #save} inserts a new
 * document or updates the one of that username (optimistic locking on {@code version}).
 */
public interface TrainerWorkloadRepository extends MongoRepository<TrainerWorkload, String> {

    Optional<TrainerWorkload> findByUsername(String username);

    /**
     * Uses the compound index on trainer first and last name.
     */
    List<TrainerWorkload> findByFirstNameAndLastName(String firstName, String lastName);
}
