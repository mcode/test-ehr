package ca.uhn.fhir.jpa.starter.cql;

import ca.uhn.fhir.jpa.starter.annotations.OnR4Condition;
import ca.uhn.fhir.rest.api.server.IRepositoryFactory;
import ca.uhn.fhir.rest.server.RestfulServer;
import org.opencds.cqf.fhir.cr.hapi.common.StringTimePeriodHandler;
import org.opencds.cqf.fhir.cr.hapi.r4.R4MeasureEvaluatorMultipleFactory;
import org.opencds.cqf.fhir.cr.hapi.r4.R4MeasureEvaluatorSingleFactory;
import org.opencds.cqf.fhir.cr.hapi.r4.measure.MeasureOperationsProvider;
import org.opencds.cqf.fhir.cr.measure.MeasureEvaluationOptions;
import org.opencds.cqf.fhir.cr.measure.common.MeasurePeriodValidator;
import org.opencds.cqf.fhir.cr.measure.r4.R4MultiMeasureService;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.ContextRefreshedEvent;

@Configuration
@Conditional({OnR4Condition.class, CqlConfigCondition.class})
@Import(StarterCqlCommonConfig.class)
public class StarterCqlR4Config {

  @Bean
  R4MeasureEvaluatorSingleFactory r4SingleMeasureEvaluatorFactory(
      IRepositoryFactory repositoryFactory,
      MeasureEvaluationOptions measureEvaluationOptions,
      MeasurePeriodValidator measurePeriodValidator) {
    return (requestDetails, measureEnvironment) ->
        new R4MultiMeasureService(
            measureEnvironment.resolve(repositoryFactory.create(requestDetails)),
            measureEvaluationOptions,
            requestDetails.getFhirServerBase(),
            measurePeriodValidator);
  }

  @Bean
  R4MeasureEvaluatorMultipleFactory r4MultipleMeasureEvaluatorFactory(
      IRepositoryFactory repositoryFactory,
      MeasureEvaluationOptions measureEvaluationOptions,
      MeasurePeriodValidator measurePeriodValidator) {
    return (requestDetails, measureEnvironment) ->
        new R4MultiMeasureService(
            measureEnvironment.resolve(repositoryFactory.create(requestDetails)),
            measureEvaluationOptions,
            requestDetails.getFhirServerBase(),
            measurePeriodValidator);
  }

  @Bean
  MeasureOperationsProvider r4MeasureOperationsProvider(
      R4MeasureEvaluatorSingleFactory singleMeasureEvaluatorFactory,
      R4MeasureEvaluatorMultipleFactory multipleMeasureEvaluatorFactory,
      StringTimePeriodHandler measurePeriodHandler) {
    return new MeasureOperationsProvider(
        singleMeasureEvaluatorFactory, multipleMeasureEvaluatorFactory, measurePeriodHandler);
  }

  @Bean
  ApplicationListener<ContextRefreshedEvent> r4CqlProviderRegistrationListener(
      ApplicationContext applicationContext, RestfulServer restfulServer) {
    return event -> {
      if (event.getApplicationContext() == applicationContext) {
        restfulServer.registerProvider(applicationContext.getBean(MeasureOperationsProvider.class));
      }
    };
  }
}
