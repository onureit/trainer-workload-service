package kz.olzhas.workload.component;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

/**
 * Runs the Cucumber component scenarios in {@code src/test/resources/features/component}. Select a subset with a
 * tag expression, e.g. {@code mvn test -Dtest=ComponentTest -Dcucumber.filter.tags="@workload-api and @negative"}.
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features/component")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "kz.olzhas.workload.component")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME,
        value = "pretty, summary, html:target/cucumber/component.html, json:target/cucumber/component.json")
public class ComponentTest {
}
