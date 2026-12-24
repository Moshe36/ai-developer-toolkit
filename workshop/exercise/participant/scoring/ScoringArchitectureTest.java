package com.example.library;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ScoringArchitectureTest {
    @Test
    void recordControllerRepositoryDependencies() throws Exception {
        JavaClasses classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.example.library");
        var violations = noClasses().that().resideInAPackage("..controller..")
                .should().accessClassesThat().resideInAPackage("..repository..")
                .allowEmptyShould(true).evaluate(classes).getFailureReport().getDetails();
        Files.write(Path.of("target", "scoring-architecture.txt"), violations.stream()
                .map(violation -> violation.replaceAll(":\\d+\\)", ")"))
                .sorted().toList(), StandardCharsets.UTF_8);
    }
}
