package io.github.danielb_02.strategizeandpuzzle.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Guardrail 04, backend part: the layers inside {@code server} (docs/brief.md, Architecture).
 *
 * <pre>
 *   api -> game -> store, with message at the bottom
 *   only game uses engine; message depends on nothing in server or engine
 * </pre>
 *
 * <p>Every layer is mandatory and no rule allows an empty match: a renamed or emptied package fails the test
 * instead of passing it unseen.
 */
@AnalyzeClasses(
        packages = LayerArchitectureTest.SERVER,
        importOptions = ImportOption.DoNotIncludeTests.class)
class LayerArchitectureTest {

    static final String SERVER = "io.github.danielb_02.strategizeandpuzzle.server";
    private static final String ENGINE = "io.github.danielb_02.strategizeandpuzzle.engine..";

    private static final String API = SERVER + ".api..";
    private static final String GAME = SERVER + ".game..";
    private static final String STORE = SERVER + ".store..";
    private static final String MESSAGE = SERVER + ".message..";

    @ArchTest
    static final ArchRule layersOnlyPointDown = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("api").definedBy(API)
            .layer("game").definedBy(GAME)
            .layer("store").definedBy(STORE)
            .layer("message").definedBy(MESSAGE)
            .whereLayer("api").mayNotBeAccessedByAnyLayer()
            .whereLayer("game").mayOnlyBeAccessedByLayers("api")
            .whereLayer("store").mayOnlyBeAccessedByLayers("game")
            .whereLayer("message").mayOnlyBeAccessedByLayers("api", "game")
            .because("api -> game -> store, with message at the bottom (docs/brief.md, Architecture)");

    @ArchTest
    static final ArchRule noCycles = slices()
            .matching(SERVER + ".(*)..")
            .should().beFreeOfCycles()
            .because("dependencies only point down");

    @ArchTest
    static final ArchRule onlyGameUsesEngine = noClasses()
            .that().resideInAPackage(SERVER + "..")
            .and().resideOutsideOfPackage(GAME)
            .should().dependOnClassesThat().resideInAPackage(ENGINE)
            .because("only game sees ranks, so a hidden rank can leak in one place only (I-02)");

    @ArchTest
    static final ArchRule apiNeverUsesStore = noClasses()
            .that().resideInAPackage(API)
            .should().dependOnClassesThat().resideInAPackage(STORE)
            .because("api only receives and sends message records; game fills them");

    @ArchTest
    static final ArchRule messageDependsOnNothingInServerOrEngine = noClasses()
            .that().resideInAPackage(MESSAGE)
            .should().dependOnClassesThat(resideInAPackage(SERVER + "..").and(not(resideInAPackage(MESSAGE))))
            .orShould().dependOnClassesThat().resideInAPackage(ENGINE)
            .because("engine types and store types must never appear in a message");

    @ArchTest
    static final ArchRule storeDependsOnNothingElseInServer = noClasses()
            .that().resideInAPackage(STORE)
            .should().dependOnClassesThat().resideInAnyPackage(API, GAME, MESSAGE)
            .because("store is the lowest layer above message and uses nothing in server");
}
