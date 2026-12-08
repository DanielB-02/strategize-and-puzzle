package io.github.danielb_02.strategizeandpuzzle.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * The engine is pure game logic: it never depends on Spring or on the server. Empty rules fail
 * (ArchUnit's default failOnEmptyShould), so this test breaks if the engine classes are not found.
 */
@AnalyzeClasses(packages = "io.github.danielb_02.strategizeandpuzzle", importOptions = ImportOption.DoNotIncludeTests.class)
class EngineArchitectureTest {

    @ArchTest
    static final ArchRule engineDoesNotDependOnSpring =
            noClasses()
                    .that()
                    .resideInAPackage("io.github.danielb_02.strategizeandpuzzle.engine..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("org.springframework..");

    @ArchTest
    static final ArchRule engineDoesNotDependOnServer =
            noClasses()
                    .that()
                    .resideInAPackage("io.github.danielb_02.strategizeandpuzzle.engine..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("io.github.danielb_02.strategizeandpuzzle.server..");
}
