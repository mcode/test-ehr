package ca.uhn.fhir.jpa.starter.cql;

import ca.uhn.fhir.jpa.starter.annotations.OnDSTU3Condition;
import ca.uhn.fhir.rest.api.server.IRepositoryFactory;
import ca.uhn.fhir.rest.server.RestfulServer;
import org.opencds.cqf.fhir.cr.hapi.dstu3.IMeasureServiceFactory;
import org.opencds.cqf.fhir.cr.hapi.dstu3.measure.MeasureOperationsProvider;
import org.opencds.cqf.fhir.cr.measure.MeasureEvaluationOptions;
import org.opencds.cqf.fhir.cr.measure.dstu3.Dstu3MeasureService;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.ContextRefreshedEvent;

@Configuration
@Conditional({OnDSTU3Condition.class, CqlConfigCondition.class})
@Import(StarterCqlCommonConfig.class)
public class StarterCqlDstu3Config {

  @Bean
  IMeasureServiceFactory dstu3MeasureServiceFactory(
      IRepositoryFactory repositoryFactory, MeasureEvaluationOptions measureEvaluationOptions) {
    return (requestDetails, measureEnvironment) ->
        new Dstu3MeasureService(
            measureEnvironment.resolve(repositoryFactory.create(requestDetails)),
            measureEvaluationOptions);
  }

  @Bean
  MeasureOperationsProvider dstu3MeasureOperationsProvider(
      IMeasureServiceFactory measureServiceFactory) {
    return new MeasureOperationsProvider(measureServiceFactory);
  }

  @Bean
  ApplicationListener<ContextRefreshedEvent> dstu3CqlProviderRegistrationListener(
      ApplicationContext applicationContext, RestfulServer restfulServer) {
    return event -> {
      if (event.getApplicationContext() == applicationContext) {
        restfulServer.registerProvider(applicationContext.getBean(MeasureOperationsProvider.class));
      }
    };
  }
}
