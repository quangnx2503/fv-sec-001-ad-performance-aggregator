package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.adperformance.aggregator.CliArgs.UsageException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CliArgsTest {

    private static String usageError(String... args) {
        return assertThrows(UsageException.class, () -> CliArgs.parse(args)).getMessage();
    }

    @Test
    void parsesAllOptions() throws UsageException {
        CliArgs cli = CliArgs.parse(new String[] {"--input", "data/in.csv", "--output", "out", "--threads", "4"});

        assertEquals(new CliArgs(Path.of("data/in.csv"), Path.of("out"), 4), cli);
    }

    @Test
    void acceptsOptionsInAnyOrder() throws UsageException {
        CliArgs cli = CliArgs.parse(new String[] {"--threads", "2", "--output", "o", "--input", "i.csv"});

        assertEquals(new CliArgs(Path.of("i.csv"), Path.of("o"), 2), cli);
    }

    @Test
    void defaultsOutputAndThreads() throws UsageException {
        CliArgs cli = CliArgs.parse(new String[] {"--input", "in.csv"});

        assertEquals(CliArgs.DEFAULT_OUTPUT, cli.output());
        assertEquals(CliArgs.defaultThreads(), cli.threads());
        assertTrue(cli.threads() >= 1 && cli.threads() <= CliArgs.MAX_THREADS);
    }

    @Test
    void rejectsMissingInput() {
        assertEquals("Missing required option --input", usageError("--output", "out"));
    }

    @Test
    void rejectsNoArguments() {
        assertEquals("Missing required option --input", usageError());
    }

    @Test
    void rejectsUnknownFlag() {
        assertEquals("Unknown option: --verbose", usageError("--input", "in.csv", "--verbose"));
    }

    @Test
    void rejectsPositionalArgument() {
        assertEquals("Unknown option: in.csv", usageError("in.csv"));
    }

    @Test
    void rejectsOptionWithoutValue() {
        assertEquals("Missing value for --input", usageError("--input"));
    }

    @Test
    void rejectsOptionFollowedByAnotherOption() {
        assertEquals("Missing value for --input", usageError("--input", "--output", "out"));
    }

    @Test
    void rejectsBlankValue() {
        assertEquals("Missing value for --output", usageError("--input", "in.csv", "--output", " "));
    }

    @Test
    void rejectsRepeatedOption() {
        assertEquals("Option given more than once: --input", usageError("--input", "a.csv", "--input", "b.csv"));
        assertEquals("Option given more than once: --threads",
                usageError("--input", "a.csv", "--threads", "1", "--threads", "2"));
    }

    @ParameterizedTest(name = "--threads {0} rejected")
    @ValueSource(strings = {"0", "33", "-1", "abc", "1.5", "99999999999"})
    void rejectsInvalidThreadCount(String threads) {
        assertEquals("--threads must be an integer from 1 to 32, was: " + threads,
                usageError("--input", "in.csv", "--threads", threads));
    }

    @Test
    void rejectsThreadsWithoutValue() {
        assertEquals("Missing value for --threads", usageError("--input", "in.csv", "--threads"));
    }

    @ParameterizedTest(name = "--threads {0} accepted")
    @ValueSource(ints = {1, 32})
    void acceptsThreadCountBounds(int threads) throws UsageException {
        assertEquals(threads,
                CliArgs.parse(new String[] {"--input", "in.csv", "--threads", Integer.toString(threads)}).threads());
    }

    @Test
    void detectsHelpRequest() {
        assertTrue(CliArgs.isHelpRequest(new String[] {"--input", "x", "--help"}));
        assertTrue(CliArgs.isHelpRequest(new String[] {"-h"}));
        assertFalse(CliArgs.isHelpRequest(new String[] {"--input", "x"}));
    }
}
