package io.github.danielb_02.strategizeandpuzzle.engine;

/**
 * The seam between the blind examples and the engine (docs/position-format.md).
 *
 * <p>GoldenExamplesTest, written once in phase 0 and protected, reads each {@code .given.txt} from the golden
 * repository, passes its text to {@link #play(String)} and compares the result with the approved outcome. The test
 * never interprets the format itself, so it never has to change when the format grows.
 *
 * <p>The first engine feature that needs examples builds this method; its plan lists this file under Allowed files.
 */
public final class PositionFormat {

    private PositionFormat() {}

    /**
     * Plays a given example and returns its outcome.
     *
     * @param given the text of a {@code .given.txt}: a position (header lines and board) or a start position with
     *     {@code moves:}, followed by the move or question under test, in the format of docs/position-format.md
     * @return the outcome in the same format: a position with its header lines, or one short outcome line such as
     *     {@code legal moves from B2: 4}
     */
    // Always throws until the first engine feature builds it; @DoNotCall would break GoldenExamplesTest's call.
    @SuppressWarnings("DoNotCallSuggester")
    public static String play(String given) {
        throw new UnsupportedOperationException(
                "not built yet: the first engine feature with examples builds PositionFormat.play");
    }
}
