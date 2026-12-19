package io.github.danielb_02.strategizeandpuzzle.engine;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Runs the blind examples from the golden repository (docs/project-plan.md, Blind examples). Written
 * once in phase 0: session D never changes it.
 *
 * <p>For every {@code golden/<feature>/V03.given.txt} it calls {@link PositionFormat#play(String)} and compares the
 * result with {@code V03.approved.txt}. A test is named {@code SCOUT V-03 (AC-2) <description>}, from the line
 * {@code V-03 (AC-2) <description>} in {@code examples/<feature>.md}.
 *
 * <p>It never shows an expected outcome: a failure message is the test name and D's own outcome, so neither the console, the Surefire
 * reports nor CI logs contain a golden file. That's also why it compares strings itself instead of using an assertion
 * that prints both sides.
 *
 * <p>This is the only test that may read files (ForbiddenAccessArchitectureTest).
 *
 * <ul>
 *   <li>{@code -Dgolden.dir=<checkout of the golden repository>}: set by scripts/run-examples.sh, locally and in the CI job "examples".
 *       Without it the test is aborted (shown as skipped), so the quick check runs without the golden repository.
 *   <li>{@code -Dgolden.feature=<feature>}: optional, runs one feature only.
 *   <li>With {@code golden.dir} set, finding no example at all is a failure, not an empty green run.
 * </ul>
 */
class GoldenExamplesTest {

    private static final Pattern GIVEN = Pattern.compile("V(\\d+)\\.given\\.txt");
    private static final Pattern EXAMPLE_LINE = Pattern.compile("^V-(\\d+)\\s+\\((AC-\\d+)\\)\\s*(.*)$");

    @TestFactory
    Stream<DynamicTest> goldenExamples() {
        String dir = System.getProperty("golden.dir", "").trim();
        Assumptions.assumeFalse(dir.isEmpty(), "no -Dgolden.dir: the blind examples run in scripts/run-examples.sh and CI");
        Path root = Path.of(dir);
        Path golden = root.resolve("golden");
        if (!Files.isDirectory(golden)) {
            throw new IllegalStateException("golden.dir has no golden/ folder: " + root.toAbsolutePath());
        }
        String only = System.getProperty("golden.feature", "").trim();

        List<DynamicTest> tests = new ArrayList<>();
        for (Path featureDir : sorted(golden)) {
            if (!Files.isDirectory(featureDir)) {
                continue;
            }
            String feature = featureDir.getFileName().toString();
            if (!only.isEmpty() && !only.equals(feature)) {
                continue;
            }
            Map<String, String[]> described = descriptions(root.resolve("examples").resolve(feature + ".md"));
            for (Path given : sorted(featureDir)) {
                Matcher m = GIVEN.matcher(given.getFileName().toString());
                if (!m.matches()) {
                    continue;
                }
                String number = m.group(1);
                String[] criterionAndText = described.getOrDefault(stripZeros(number), new String[] {"?", ""});
                String name = (feature.toUpperCase(Locale.ROOT) + " V-" + number + " (" + criterionAndText[0] + ") "
                                + criterionAndText[1])
                        .strip();
                Path approved = featureDir.resolve("V" + number + ".approved.txt");
                tests.add(DynamicTest.dynamicTest(name, () -> run(name, given, approved)));
            }
        }
        if (tests.isEmpty()) {
            // A wrong folder or a mistyped feature name must not look like a green run.
            throw new IllegalStateException("no examples found in " + golden.toAbsolutePath()
                    + (only.isEmpty() ? "" : " for feature \"" + only + "\""));
        }
        return tests.stream();
    }

    private static void run(String name, Path given, Path approved) {
        if (!Files.isRegularFile(approved)) {
            throw new AssertionError(name + ": no approved file next to " + given.getFileName() + " (approve-examples.sh)");
        }
        String outcome;
        try {
            outcome = PositionFormat.play(read(given));
        } catch (RuntimeException e) {
            throw new AssertionError(name + "\nD's outcome: the engine threw " + e, e);
        }
        if (outcome == null || !normalise(outcome).equals(normalise(read(approved)))) {
            // Only D's own outcome, never the expected one.
            throw new AssertionError(name + "\nD's outcome:\n" + outcome);
        }
    }

    /** Example number without leading zeros, mapped to {criterion, description}, from examples/<feature>.md. */
    private static Map<String, String[]> descriptions(Path examples) {
        Map<String, String[]> result = new HashMap<>();
        if (!Files.isRegularFile(examples)) {
            return result;
        }
        for (String line : read(examples).lines().toList()) {
            Matcher m = EXAMPLE_LINE.matcher(line.strip().replaceFirst("^#+\\s*", ""));
            if (m.matches()) {
                result.putIfAbsent(stripZeros(m.group(1)), new String[] {m.group(2), m.group(3).strip()});
            }
        }
        return result;
    }

    /** Line endings and trailing spaces don't count (docs/position-format.md: spaces at the end are removed). */
    private static String normalise(String text) {
        return text.lines().map(String::stripTrailing).reduce((a, b) -> a + "\n" + b).orElse("").strip();
    }

    private static String stripZeros(String number) {
        return number.replaceFirst("^0+(?=\\d)", "");
    }

    private static List<Path> sorted(Path dir) {
        try (Stream<Path> files = Files.list(dir)) {
            return files.sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
