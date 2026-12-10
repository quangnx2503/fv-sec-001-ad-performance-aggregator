package com.adperformance.aggregator;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** Validated command-line options. Parsing never touches the file system. */
record CliArgs(Path input, Path output, int threads) {

    static final int MAX_THREADS = 32;
    static final Path DEFAULT_OUTPUT = Path.of("results");

    static final String USAGE = """
            Usage: java -jar ad-aggregator.jar --input <file.csv> [--output <dir>] [--threads <n>]
              --input <file.csv>  CSV file to aggregate (required)
              --output <dir>      directory for top10_ctr.csv and top10_cpa.csv (default: results)
              --threads <n>       worker threads, 1-32 (default: available processors, at most 32)
              --help, -h          show this help""";

    private static final String INPUT = "--input";
    private static final String OUTPUT = "--output";
    private static final String THREADS = "--threads";

    /** A command line that cannot be used; maps to exit code 2. */
    static final class UsageException extends Exception {

        UsageException(String message) {
            super(message);
        }
    }

    static boolean isHelpRequest(String[] args) {
        for (String arg : args) {
            if (arg.equals("--help") || arg.equals("-h")) {
                return true;
            }
        }
        return false;
    }

    static CliArgs parse(String[] args) throws UsageException {
        Path input = null;
        Path output = null;
        Integer threads = null;
        for (int i = 0; i < args.length; i += 2) {
            String option = args[i];
            if (!option.equals(INPUT) && !option.equals(OUTPUT) && !option.equals(THREADS)) {
                throw new UsageException("Unknown option: " + option);
            }
            String value = valueOf(args, i);
            switch (option) {
                case INPUT -> input = toPath(option, value, input);
                case OUTPUT -> output = toPath(option, value, output);
                default -> {
                    if (threads != null) {
                        throw duplicate(option);
                    }
                    threads = toThreadCount(value);
                }
            }
        }
        if (input == null) {
            throw new UsageException("Missing required option " + INPUT);
        }
        return new CliArgs(input, output == null ? DEFAULT_OUTPUT : output,
                threads == null ? defaultThreads() : threads);
    }

    static int defaultThreads() {
        return Math.min(Runtime.getRuntime().availableProcessors(), MAX_THREADS);
    }

    private static String valueOf(String[] args, int optionIndex) throws UsageException {
        int valueIndex = optionIndex + 1;
        if (valueIndex >= args.length || args[valueIndex].isBlank() || args[valueIndex].startsWith("--")) {
            throw new UsageException("Missing value for " + args[optionIndex]);
        }
        return args[valueIndex];
    }

    private static Path toPath(String option, String value, Path current) throws UsageException {
        if (current != null) {
            throw duplicate(option);
        }
        try {
            return Path.of(value);
        } catch (InvalidPathException e) {
            throw new UsageException("Invalid path for " + option + ": " + value);
        }
    }

    private static int toThreadCount(String value) throws UsageException {
        int threads;
        try {
            threads = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw invalidThreads(value);
        }
        if (threads < 1 || threads > MAX_THREADS) {
            throw invalidThreads(value);
        }
        return threads;
    }

    private static UsageException invalidThreads(String value) {
        return new UsageException(THREADS + " must be an integer from 1 to " + MAX_THREADS + ", was: " + value);
    }

    private static UsageException duplicate(String option) {
        return new UsageException("Option given more than once: " + option);
    }
}
