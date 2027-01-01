// House rules as code - ArchUnit architecture tests (template).
// Copy into the backend test tree and set the base package.
// Mechanical rules live here so they can be deleted from prose guideline skills.
// Layout and naming follow backend-dev-guidelines (project-structure.md).
//
// Legacy code: rules wrapped in freeze() record existing violations in a store on the
// first run and fail only on new ones. Enable store creation once in
// src/test/resources/archunit.properties: freeze.store.default.allowStoreCreation=true
// and commit the generated store. Unwrap freeze() when the store is empty.
package architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.base.DescribedPredicate.alwaysTrue;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static com.tngtech.archunit.library.freeze.FreezingArchRule.freeze;

@AnalyzeClasses(packages = "com.example", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchUnitHouseRules {

    // Cross-feature access goes through the other feature's service (and the domain records it returns),
    // never its repository, client, store or wire DTOs.
    @ArchTest
    static final ArchRule features_meet_only_through_services = freeze(
        slices().matching("..feature.(*)..").should().notDependOnEachOther()
            .ignoreDependency(alwaysTrue(), resideInAnyPackage("..service..", "..model..")));

    @ArchTest
    static final ArchRule infrastructure_does_not_import_features =
        noClasses().that().resideInAPackage("..infrastructure..")
            .should().dependOnClassesThat().resideInAPackage("..feature..")
            .allowEmptyShould(true);

    // shortcut: does not catch a controller injecting another feature's service; needs a custom condition, add it if review keeps finding it.
    @ArchTest
    static final ArchRule controllers_use_only_services = freeze(
        noClasses().that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAnyPackage("..repository..", "..client..", "..store.."));

    @ArchTest
    static final ArchRule enums_are_prefixed_with_e = freeze(
        classes().that().areEnums().should().haveSimpleNameStartingWith("E"));

    // Also flags field @Value; config belongs in @ConfigurationProperties records.
    @ArchTest
    static final ArchRule no_field_injection = freeze(NO_CLASSES_SHOULD_USE_FIELD_INJECTION);
}
