package kz.olzhas.workload.repository;

import jakarta.validation.ConstraintViolationException;

import kz.olzhas.workload.MongoTestContainer;
import kz.olzhas.workload.config.MongoConfig;
import kz.olzhas.workload.config.MongoSchemaInitializer;
import kz.olzhas.workload.model.TrainerWorkload;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataMongoTest
@ImportAutoConfiguration(ValidationAutoConfiguration.class)
@Import({MongoTestContainer.class, MongoConfig.class, MongoSchemaInitializer.class})
class TrainerWorkloadRepositoryTest {
    @Autowired
    private TrainerWorkloadRepository repository;
    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    @Test
    void documentIsSavedFoundAndUpdatedByUsername() {
        TrainerWorkload workload = new TrainerWorkload("Jane.Doe", "Jane", "Doe", true);
        workload.addTraining(LocalDate.of(2026, 12, 20), 60);
        repository.save(workload);

        TrainerWorkload found = repository.findByUsername("Jane.Doe").orElseThrow();
        found.addTraining(LocalDate.of(2026, 12, 21), 30);
        repository.save(found);

        TrainerWorkload updated = repository.findByUsername("Jane.Doe").orElseThrow();
        assertThat(updated.getMonthlyDuration(2026, 12)).isEqualTo(90);
        assertThat(updated.getVersion()).isEqualTo(1L);
        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findByUsername("Nobody")).isEmpty();
    }

    @Test
    void documentHasTheFieldsAndTypesOfTheTask() {
        TrainerWorkload workload = new TrainerWorkload("Jane.Doe", "Jane", "Doe", true);
        workload.addTraining(LocalDate.of(2026, 12, 20), 60);
        repository.save(workload);

        Document stored = mongoTemplate.getCollection(TrainerWorkload.COLLECTION).find().first();

        assertThat(stored).containsEntry("trainerUsername", "Jane.Doe")
                .containsEntry("trainerFirstName", "Jane")
                .containsEntry("trainerLastName", "Doe")
                .containsEntry("trainerStatus", true);
        Document month = stored.getList("years", Document.class).get(0).getList("months", Document.class).get(0);
        assertThat(month.get("month")).isEqualTo(12);
        assertThat(month.get("trainingsSummaryDuration")).isInstanceOf(Integer.class).isEqualTo(60);
    }

    @Test
    void trainersAreFoundByFirstAndLastNameThroughTheCompoundIndex() {
        repository.saveAll(List.of(new TrainerWorkload("Jane.Doe", "Jane", "Doe", true),
                new TrainerWorkload("Jane.Doe1", "Jane", "Doe", false),
                new TrainerWorkload("John.Doe", "John", "Doe", true)));

        assertThat(repository.findByFirstNameAndLastName("Jane", "Doe"))
                .extracting(TrainerWorkload::getUsername)
                .containsExactlyInAnyOrder("Jane.Doe", "Jane.Doe1");
        assertThat(winningPlan(new Document("trainerFirstName", "Jane").append("trainerLastName", "Doe")))
                .contains("IXSCAN", TrainerWorkload.NAME_INDEX);
    }

    @Test
    void searchByUsernameUsesTheUniqueIndex() {
        assertThat(winningPlan(new Document("trainerUsername", "Jane.Doe")))
                .contains("IXSCAN", TrainerWorkload.USERNAME_INDEX);
    }

    @Test
    void indexesAreCreated() {
        List<IndexInfo> indexes = mongoTemplate.indexOps(TrainerWorkload.class).getIndexInfo();

        assertThat(indexes).anySatisfy(index -> {
            assertThat(index.getName()).isEqualTo(TrainerWorkload.USERNAME_INDEX);
            assertThat(index.isUnique()).isTrue();
            assertThat(index.getIndexFields()).extracting(field -> field.getKey())
                    .containsExactly("trainerUsername");
        });
        assertThat(indexes).anySatisfy(index -> {
            assertThat(index.getName()).isEqualTo(TrainerWorkload.NAME_INDEX);
            assertThat(index.getIndexFields()).extracting(field -> field.getKey())
                    .containsExactly("trainerFirstName", "trainerLastName");
        });
    }

    @Test
    void usernameIsUnique() {
        repository.save(new TrainerWorkload("Jane.Doe", "Jane", "Doe", true));

        assertThatThrownBy(() -> repository.save(new TrainerWorkload("Jane.Doe", "Janet", "Doe", true)))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void concurrentUpdatesOfOneDocumentAreDetected() {
        repository.save(new TrainerWorkload("Jane.Doe", "Jane", "Doe", true));
        TrainerWorkload first = repository.findByUsername("Jane.Doe").orElseThrow();
        TrainerWorkload second = repository.findByUsername("Jane.Doe").orElseThrow();
        first.addTraining(LocalDate.of(2026, 12, 1), 10);
        repository.save(first);
        second.addTraining(LocalDate.of(2026, 12, 2), 20);

        assertThatThrownBy(() -> repository.save(second)).isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void invalidDocumentsAreRejectedBeforeSaving() {
        assertThatThrownBy(() -> repository.save(new TrainerWorkload("Jane.Doe", " ", "Doe", true)))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("firstName");
    }

    @Test
    void schemaValidatorRejectsDocumentsWrittenAroundTheApplication() {
        Document missingStatus = new Document("trainerUsername", "Raw.Doc").append("trainerFirstName", "Raw")
                .append("trainerLastName", "Doc").append("years", List.of());
        Document textDuration = new Document("trainerUsername", "Raw.Text").append("trainerFirstName", "Raw")
                .append("trainerLastName", "Text").append("trainerStatus", true)
                .append("years", List.of(new Document("year", 2026).append("months",
                        List.of(new Document("month", 12).append("trainingsSummaryDuration", "sixty")))));

        assertThatThrownBy(() -> mongoTemplate.insert(missingStatus, TrainerWorkload.COLLECTION))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> mongoTemplate.insert(textDuration, TrainerWorkload.COLLECTION))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private String winningPlan(Document filter) {
        Document explain = mongoTemplate.executeCommand(new Document("explain",
                new Document("find", TrainerWorkload.COLLECTION).append("filter", filter)));

        return explain.get("queryPlanner", Document.class).get("winningPlan", Document.class).toJson();
    }
}
