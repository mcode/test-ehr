package ca.uhn.fhir.jpa.starter.cql;

import ca.uhn.fhir.interceptor.model.RequestPartitionId;
import ca.uhn.fhir.jpa.api.dao.DaoRegistry;
import ca.uhn.fhir.jpa.cache.IResourceChangeEvent;
import ca.uhn.fhir.jpa.cache.IResourceChangeListenerRegistry;
import ca.uhn.fhir.jpa.cache.ResourceChangeListenerRegistryInterceptor;
import ca.uhn.fhir.jpa.searchparam.SearchParameterMap;
import java.time.ZoneOffset;
import java.util.Collection;
import org.hl7.fhir.instance.model.api.IIdType;
import org.opencds.cqf.fhir.cql.EvaluationSettings;
import org.opencds.cqf.fhir.cr.hapi.common.CodeCacheResourceChangeListener;
import org.opencds.cqf.fhir.cr.hapi.common.ElmCacheResourceChangeListener;
import org.opencds.cqf.fhir.cr.hapi.common.StringTimePeriodHandler;
import org.opencds.cqf.fhir.cr.hapi.config.RepositoryConfig;
import org.opencds.cqf.fhir.cr.measure.MeasureEvaluationOptions;
import org.opencds.cqf.fhir.cr.measure.common.MeasurePeriodValidator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

// Imported only through the enabled, version-specific CQL configurations.
@Import(RepositoryConfig.class)
public class StarterCqlCommonConfig {

  @Bean
  EvaluationSettings cqlEvaluationSettings() {
    return EvaluationSettings.getDefault();
  }

  @Bean
  MeasureEvaluationOptions measureEvaluationOptions(EvaluationSettings cqlEvaluationSettings) {
    MeasureEvaluationOptions measureOptions = new MeasureEvaluationOptions();
    measureOptions.setEvaluationSettings(cqlEvaluationSettings);
    return measureOptions;
  }

  @Bean
  StringTimePeriodHandler measurePeriodHandler() {
    return new StringTimePeriodHandler(ZoneOffset.UTC);
  }

  @Bean
  MeasurePeriodValidator measurePeriodValidator() {
    return new MeasurePeriodValidator();
  }

  @Bean
  ElmCacheResourceChangeListener libraryCacheInvalidationListener(
      IResourceChangeListenerRegistry changeListenerRegistry,
      DaoRegistry daoRegistry,
      EvaluationSettings cqlEvaluationSettings) {
    ElmCacheResourceChangeListener libraryCacheListener =
        new ElmCacheResourceChangeListener(daoRegistry, cqlEvaluationSettings.getLibraryCache()) {
          // Evict unversioned lookups and compiled dependents when a Library changes.
          @Override
          public void handleInit(Collection<IIdType> resourceIds) {
            cqlEvaluationSettings.getLibraryCache().clear();
          }

          @Override
          public void handleChange(IResourceChangeEvent resourceChangeEvent) {
            if (resourceChangeEvent != null && !resourceChangeEvent.isEmpty()) {
              cqlEvaluationSettings.getLibraryCache().clear();
            }
          }
        };
    changeListenerRegistry.registerResourceResourceChangeListener(
        "Library",
        RequestPartitionId.allPartitions(),
        SearchParameterMap.newSynchronous(),
        libraryCacheListener,
        1000);
    return libraryCacheListener;
  }

  @Bean
  CodeCacheResourceChangeListener valueSetCacheInvalidationListener(
      IResourceChangeListenerRegistry changeListenerRegistry,
      DaoRegistry daoRegistry,
      EvaluationSettings cqlEvaluationSettings) {
    CodeCacheResourceChangeListener valueSetCacheListener =
        new CodeCacheResourceChangeListener(daoRegistry, cqlEvaluationSettings.getValueSetCache());
    changeListenerRegistry.registerResourceResourceChangeListener(
        "ValueSet",
        RequestPartitionId.allPartitions(),
        SearchParameterMap.newSynchronous(),
        valueSetCacheListener,
        1000);
    return valueSetCacheListener;
  }

  @Bean
  ResourceChangeListenerRegistryInterceptor resourceChangeListenerRegistryInterceptor() {
    return new ResourceChangeListenerRegistryInterceptor();
  }
}
