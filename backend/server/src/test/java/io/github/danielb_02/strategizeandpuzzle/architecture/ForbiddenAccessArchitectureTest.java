package io.github.danielb_02.strategizeandpuzzle.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Only GoldenExamplesTest reads files in {@code engine}. Neither engine nor any other engine test may open a file,
 * read the environment, start a process or use reflection, so the code that runs next to the blind examples (the
 * CI job "examples" builds and runs only engine) can't read them and print them.
 *
 * <p>The server's tests are not restricted: they never run next to the golden files (review G-7).
 *
 * <p>The list of forbidden routes is a list of known routes, not a proof. A build file can still run anything, so
 * a change to a pom.xml is read in review.
 */
class ForbiddenAccessArchitectureTest {

    private static final String ROOT = "io.github.danielb_02.strategizeandpuzzle";
    private static final String ENGINE = ROOT + ".engine";
    private static final String GOLDEN_EXAMPLES_TEST = ENGINE + ".GoldenExamplesTest";

    /** Relative to backend/server, the working directory of the tests. Built first in the reactor. */
    private static final Path ENGINE_TEST_CLASSES = Path.of("../engine/target/test-classes");

    private static final Set<String> FORBIDDEN_PACKAGES = Set.of(
            "java.io",
            "java.nio.file",
            "java.nio.channels",
            "java.lang.reflect",
            "javax.xml");

    /** java.io types that can't open anything: exceptions and System.out. */
    private static final Set<Class<?>> HARMLESS_IO = Set.of(IOException.class, UncheckedIOException.class, PrintStream.class);

    private static final Set<String> FORBIDDEN_CLASSES = Set.of(
            "java.lang.ProcessBuilder",
            "java.lang.invoke.MethodHandles",
            "java.lang.invoke.MethodHandles$Lookup");

    /** Owner -> forbidden method names (a prefix ends with *). */
    private static final Map<String, Set<String>> FORBIDDEN_METHODS = Map.of(
            "java.lang.System", Set.of("getenv", "load", "loadLibrary"),
            "java.lang.Runtime", Set.of("exec", "load", "loadLibrary"),
            "java.lang.Class", Set.of("forName", "getDeclared*", "getField*", "getMethod*", "getConstructor*",
                    "getRecordComponents", "getResource*"),
            "java.lang.ClassLoader", Set.of("getResource*", "getSystemResource*", "loadClass"));

    private static final DescribedPredicate<JavaAccess<?>> FORBIDDEN_ACCESS =
            DescribedPredicate.describe("a file, the environment, a process or reflection",
                    ForbiddenAccessArchitectureTest::isForbidden);

    @Test
    void engineDoesNotTouchFilesEnvironmentOrReflection() {
        JavaClasses engine = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ENGINE);
        assertThat(engine).as("engine's main classes on the classpath").isNotEmpty();

        rule(ENGINE + "..").check(engine);
    }

    @Test
    void engineTestsDoNotTouchFilesEnvironmentOrReflection() {
        assertThat(Files.isDirectory(ENGINE_TEST_CLASSES))
                .as("%s is missing: run the server tests from the root, or with -am, so engine is built first",
                        ENGINE_TEST_CLASSES.toAbsolutePath().normalize())
                .isTrue();
        JavaClasses engineTests = new ClassFileImporter().importPath(ENGINE_TEST_CLASSES);

        rule(ENGINE + "..").check(engineTests);
    }

    private static ArchRule rule(String packages) {
        return noClasses()
                .that().resideInAPackage(packages)
                .and().doNotHaveFullyQualifiedName(GOLDEN_EXAMPLES_TEST)
                .should().accessTargetWhere(FORBIDDEN_ACCESS)
                .because("only GoldenExamplesTest may read files, so no engine code can see the blind examples");
    }

    private static boolean isForbidden(JavaAccess<?> access) {
        JavaClass owner = access.getTargetOwner();
        String name = access.getTarget().getName();
        if (HARMLESS_IO.stream().anyMatch(owner::isAssignableTo)) {
            return false;
        }
        if (FORBIDDEN_PACKAGES.stream().anyMatch(p -> owner.getPackageName().equals(p)
                || owner.getPackageName().startsWith(p + "."))) {
            return true;
        }
        if (FORBIDDEN_CLASSES.contains(owner.getName())) {
            return true;
        }
        return FORBIDDEN_METHODS.entrySet().stream()
                .filter(e -> owner.isAssignableTo(e.getKey()))
                .flatMap(e -> e.getValue().stream())
                .anyMatch(m -> m.endsWith("*") ? name.startsWith(m.substring(0, m.length() - 1)) : name.equals(m));
    }
}
