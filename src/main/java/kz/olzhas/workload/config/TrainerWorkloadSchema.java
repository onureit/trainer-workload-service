package kz.olzhas.workload.config;

import kz.olzhas.workload.model.TrainerWorkload;

import org.springframework.data.mongodb.core.schema.JsonSchemaObject;
import org.springframework.data.mongodb.core.schema.JsonSchemaProperty;
import org.springframework.data.mongodb.core.schema.MongoJsonSchema;

import static kz.olzhas.workload.model.TrainerWorkload.FIRST_NAME;
import static kz.olzhas.workload.model.TrainerWorkload.LAST_NAME;
import static kz.olzhas.workload.model.TrainerWorkload.MONTH;
import static kz.olzhas.workload.model.TrainerWorkload.MONTHS;
import static kz.olzhas.workload.model.TrainerWorkload.STATUS;
import static kz.olzhas.workload.model.TrainerWorkload.TRAININGS_SUMMARY_DURATION;
import static kz.olzhas.workload.model.TrainerWorkload.USERNAME;
import static kz.olzhas.workload.model.TrainerWorkload.YEAR;
import static kz.olzhas.workload.model.TrainerWorkload.YEARS;

/**
 * {@code $jsonSchema} validator of the {@value TrainerWorkload#COLLECTION} collection, enforced by MongoDB itself:
 * trainer username, first name, last name (non-empty strings), status (boolean) and years, each with its months
 * and their trainings summary duration (number).
 */
public final class TrainerWorkloadSchema {

    private TrainerWorkloadSchema() {
    }

    public static MongoJsonSchema create() {
        return MongoJsonSchema.builder()
                .required(USERNAME, FIRST_NAME, LAST_NAME, STATUS, YEARS)
                .properties(
                        JsonSchemaProperty.string(USERNAME).minLength(1),
                        JsonSchemaProperty.string(FIRST_NAME).minLength(1),
                        JsonSchemaProperty.string(LAST_NAME).minLength(1),
                        JsonSchemaProperty.bool(STATUS),
                        JsonSchemaProperty.array(YEARS).items(year()))
                .build();
    }

    private static JsonSchemaObject year() {
        return JsonSchemaObject.object()
                .required(YEAR, MONTHS)
                .properties(
                        JsonSchemaProperty.int32(YEAR).gte(2000),
                        JsonSchemaProperty.array(MONTHS).items(month()));
    }

    private static JsonSchemaObject month() {
        return JsonSchemaObject.object()
                .required(MONTH, TRAININGS_SUMMARY_DURATION)
                .properties(
                        JsonSchemaProperty.int32(MONTH).gte(1).lte(12),
                        JsonSchemaProperty.int32(TRAININGS_SUMMARY_DURATION).gte(0));
    }
}
