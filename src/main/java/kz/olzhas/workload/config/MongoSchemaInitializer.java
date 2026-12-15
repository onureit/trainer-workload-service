package kz.olzhas.workload.config;

import kz.olzhas.workload.model.TrainerWorkload;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.data.mongodb.core.CollectionOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.MongoPersistentEntityIndexResolver;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.data.mongodb.core.schema.MongoJsonSchema;
import org.springframework.stereotype.Component;

/**
 * Creates the collection with its schema validator and the indexes declared on {@link TrainerWorkload}. Runs while
 * the context starts, so everything is in place before the Kafka listeners consume the first event.
 */
@Component
public class MongoSchemaInitializer implements InitializingBean {
    private static final Logger LOGGER = LoggerFactory.getLogger(MongoSchemaInitializer.class);

    private final MongoTemplate mongoTemplate;
    private final MongoMappingContext mappingContext;

    public MongoSchemaInitializer(MongoTemplate mongoTemplate, MongoMappingContext mappingContext) {
        this.mongoTemplate = mongoTemplate;
        this.mappingContext = mappingContext;
    }

    @Override
    public void afterPropertiesSet() {
        applySchema();
        ensureIndexes();
    }

    private void applySchema() {
        MongoJsonSchema schema = TrainerWorkloadSchema.create();
        if (mongoTemplate.collectionExists(TrainerWorkload.class)) {
            mongoTemplate.executeCommand(new Document("collMod", TrainerWorkload.COLLECTION)
                    .append("validator", schema.toDocument())
                    .append("validationLevel", "strict")
                    .append("validationAction", "error"));
            LOGGER.info("Updated the schema validator of collection {}", TrainerWorkload.COLLECTION);
        } else {
            mongoTemplate.createCollection(TrainerWorkload.class,
                    CollectionOptions.empty().schema(schema).strictValidation().failOnValidationError());
            LOGGER.info("Created collection {} with its schema validator", TrainerWorkload.COLLECTION);
        }
    }

    private void ensureIndexes() {
        IndexOperations indexes = mongoTemplate.indexOps(TrainerWorkload.class);
        new MongoPersistentEntityIndexResolver(mappingContext).resolveIndexFor(TrainerWorkload.class)
                .forEach(index -> {
                    String name = indexes.ensureIndex(index);
                    LOGGER.info("Ensured index {} on collection {}", name, TrainerWorkload.COLLECTION);
                });
    }
}
