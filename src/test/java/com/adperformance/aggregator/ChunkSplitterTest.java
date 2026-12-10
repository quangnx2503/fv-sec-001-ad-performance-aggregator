package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.adperformance.aggregator.ChunkSplitter.ByteRange;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChunkSplitterTest {

    @TempDir
    Path dir;

    private Path write(String content) throws IOException {
        return Files.writeString(dir.resolve("input.csv"), content);
    }

    private static List<ByteRange> split(Path file, int parts) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            return ChunkSplitter.split(channel, parts);
        }
    }

    private static String manyLines(int count) {
        StringBuilder content = new StringBuilder("campaign_id,date,impressions,clicks,spend,conversions\r\n");
        for (int i = 0; i < count; i++) {
            content.append("CMP").append(i % 7).append(",2025-01-01,").append(i * 13).append(",")
                    .append(i).append(",").append(i).append(".5,").append(i % 3).append("\r\n");
        }
        return content.toString();
    }

    private static void assertContiguousNewlineAligned(byte[] bytes, List<ByteRange> ranges) {
        long expectedStart = 0;
        for (ByteRange range : ranges) {
            assertEquals(expectedStart, range.start(), "ranges must be contiguous");
            assertTrue(range.end() > range.start(), "ranges must be non-empty");
            if (range.start() > 0) {
                assertEquals('\n', bytes[(int) range.start() - 1], "range must start right after a newline");
            }
            expectedStart = range.end();
        }
        assertEquals(bytes.length, expectedStart, "ranges must cover the whole file");
    }

    @ParameterizedTest(name = "{0} parts")
    @ValueSource(ints = {1, 2, 3, 4, 7, 8, 16, 32})
    void boundariesAlwaysLandRightAfterNewline(int parts) throws IOException {
        Path file = write(manyLines(500));
        List<ByteRange> ranges = split(file, parts);
        assertEquals(parts, ranges.size());
        assertContiguousNewlineAligned(Files.readAllBytes(file), ranges);
    }

    @Test
    void handlesFileWithoutTrailingNewline() throws IOException {
        String content = manyLines(50);
        Path file = write(content + "CMP9,2025-01-01,1,1,1,1");
        List<ByteRange> ranges = split(file, 4);
        assertContiguousNewlineAligned(Files.readAllBytes(file), ranges);
    }

    @Test
    void returnsNoRangesForEmptyFile() throws IOException {
        assertTrue(split(write(""), 8).isEmpty());
    }

    @Test
    void returnsSingleRangeForHeaderOnlyFile() throws IOException {
        Path file = write("campaign_id,date,impressions,clicks,spend,conversions\r\n");
        assertEquals(List.of(new ByteRange(0, Files.size(file))), split(file, 8));
    }

    @Test
    void returnsAtMostOneRangePerLineWhenThreadsExceedLines() throws IOException {
        Path file = write("a,2025-01-01,1,1,1,1\nb,2025-01-01,1,1,1,1\nc,2025-01-01,1,1,1,1\n");
        List<ByteRange> ranges = split(file, 32);
        assertTrue(ranges.size() <= 3, "got " + ranges);
        assertContiguousNewlineAligned(Files.readAllBytes(file), ranges);
    }

    @Test
    void keepsSingleUnterminatedLineInOneRange() throws IOException {
        Path file = write("CMP1,2025-01-01,1,1,1,1");
        assertEquals(List.of(new ByteRange(0, Files.size(file))), split(file, 16));
    }

    @Test
    void rejectsZeroParts() throws IOException {
        Path file = write("x\n");
        assertThrows(IllegalArgumentException.class, () -> split(file, 0));
    }
}
