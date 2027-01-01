// House rules as code - ArchUnit architecture tests (template).
// Copy into the backend test tree, adjust base package and layer names.
// Mechanical rules live here so they can be deleted from prose guideline skills.
package architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "com.example", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchUnitHouseRules {

    // Package by feature: features must not depend on each other's internals.
    @ArchTest
    static final ArchRule features_are_isolated =
        slices().matching("..features.(*)..").should().notDependOnEachOther();

    // Layers: controllers talk to services, never to repositories directly.
    @ArchTest
    static final ArchRule controllers_do_not_access_repositories =
        noClasses().that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..");

    // Naming conventions from the backend guideline skill.
    @ArchTest
    static final ArchRule enums_are_prefixed_with_e =
        classes().that().areEnums().should().haveSimpleNameStartingWith("E");

    @ArchTest
    static final ArchRule graphql_types_are_suffixed =
        classes().that().resideInAPackage("..graphql..")
            .should().haveSimpleNameEndingWith("Gql")
            .orShould().haveSimpleNameEndingWith("InputDto");

    // No field injection; constructor injection only.
    @ArchTest
    static final ArchRule no_field_injection =
        noClasses().should().accessTargetWhere(
            target -> target.getName().equals("org.springframework.beans.factory.annotation.Autowired")
                      && target.getOwner().isField());
}
