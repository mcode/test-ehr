package org.hl7.codex.rems.architecture;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.library.dependencies.SliceAssignment;
import com.tngtech.archunit.library.dependencies.SliceIdentifier;
import org.junit.Test;

public class ApplicationDependencyCycleTest {

  @Test
  public void applicationClassesShouldBeFreeOfCycles() {
    // Checks application classes, not Spring's runtime bean wiring inside HAPI.
    JavaClasses applicationClasses = new ClassFileImporter()
        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
        .importPackages(
            "ca.uhn.fhir.jpa.starter",
            "org.hl7.davinci.ehrserver",
            "org.hl7.codex.rems.script");

    slices().assignedFrom(new SliceAssignment() {
      @Override
      public SliceIdentifier getIdentifierOf(JavaClass javaClass) {
        // Keep nested and anonymous classes with their enclosing top-level class.
        return SliceIdentifier.of(javaClass.getName().split("\\$", 2)[0]);
      }

      @Override
      public String getDescription() {
        return "application top-level classes";
      }
    }).should().beFreeOfCycles().check(applicationClasses);
  }
}
