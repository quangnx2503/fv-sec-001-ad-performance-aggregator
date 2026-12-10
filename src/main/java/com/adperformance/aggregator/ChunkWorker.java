package com.adperformance.aggregator;

import com.adperformance.aggregator.ChunkSplitter.ByteRange;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * Aggregates one newline-aligned byte range of the input. It reads through one reused heap buffer,
 * carries a partial line over between reads, and keeps its own campaign map and {@link ParseReport},
 * so the hot loop shares nothing with other workers.
 *
 * <p>Each worker opens its own {@link FileChannel}: on Windows, positional reads on a shared channel are
 * serialised by a lock.
 */
final class ChunkWorker implements Callable<ChunkWorker.ChunkResult> {

    static final int DEFAULT_BUFFER_SIZE = 4 << 20;

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    record ChunkResult(Map<String, CampaignStats> stats, ParseReport report) {
    }

    private final Path input;
    private final ByteRange range;
    private final int bufferSize;
    private final RowParser parser = new RowParser();
    private final ParseReport report = new ParseReport();
    private final CampaignTable campaigns = new CampaignTable();
    private boolean expectHeader;

    ChunkWorker(Path input, ByteRange range, boolean firstChunk, int bufferSize) {
        if (bufferSize < 1) {
            throw new IllegalArgumentException("bufferSize must be >= 1, was " + bufferSize);
        }
        this.input = input;
        this.range = range;
        this.expectHeader = firstChunk;
        this.bufferSize = bufferSize;
    }

    @Override
    public ChunkResult call() throws IOException {
        try (FileChannel channel = FileChannel.open(input, StandardOpenOption.READ)) {
            long position = range.start();
            if (expectHeader) {
                position += byteOrderMarkLength(channel, position);
            }
            readLines(channel, position);
        }
        return new ChunkResult(campaigns.statsById(), report);
    }

    private void readLines(FileChannel channel, long startPosition) throws IOException {
        byte[] buf = new byte[bufferSize];
        ByteBuffer window = ByteBuffer.wrap(buf);
        long position = startPosition;
        int filled = 0;
        boolean skippingOverlongLine = false;
        while (position < range.end()) {
            int scanFrom = filled;
            window.limit((int) Math.min(bufferSize, filled + (range.end() - position)));
            window.position(filled);
            int read = channel.read(window, position);
            if (read < 0) {
                throw new EOFException("Input ended early at byte " + position + "; was it modified while reading?");
            }
            position += read;
            filled += read;

            int lineStart = 0;
            for (int i = scanFrom; i < filled; i++) {
                if (buf[i] == '\n') {
                    if (skippingOverlongLine) {
                        skippingOverlongLine = false;
                    } else {
                        processLine(buf, lineStart, i);
                    }
                    lineStart = i + 1;
                }
            }

            if (skippingOverlongLine) {
                filled = 0;
            } else if (lineStart == 0 && filled == bufferSize) {
                recordOverlongLine();
                skippingOverlongLine = true;
                filled = 0;
            } else {
                filled -= lineStart;
                System.arraycopy(buf, lineStart, buf, 0, filled);
            }
        }
        if (!skippingOverlongLine && filled > 0) {
            processLine(buf, 0, filled);
        }
    }

    private void processLine(byte[] buf, int start, int end) {
        report.recordLine();
        if (expectHeader) {
            expectHeader = false;
            if (RowParser.isHeader(buf, start, end)) {
                return;
            }
        }
        if (!parser.parse(buf, start, end)) {
            report.recordMalformed(report.lineCount());
            return;
        }
        campaigns.statsFor(buf, parser.keyStart(), parser.keyEnd())
                .add(parser.impressions(), parser.clicks(), parser.spendCents(), parser.conversions());
        report.recordValid();
        if (parser.clicks() > parser.impressions()) {
            report.recordClicksAboveImpressions();
        }
        if (parser.conversions() > parser.clicks()) {
            report.recordConversionsAboveClicks();
        }
    }

    /** A line that does not fit in the buffer is counted as malformed and skipped up to its {@code \n}. */
    private void recordOverlongLine() {
        report.recordLine();
        expectHeader = false;
        report.recordMalformed(report.lineCount());
    }

    private static int byteOrderMarkLength(FileChannel channel, long position) throws IOException {
        ByteBuffer head = ByteBuffer.allocate(UTF8_BOM.length);
        int read = 0;
        while (head.hasRemaining() && read >= 0) {
            read = channel.read(head, position + head.position());
        }
        boolean hasBom = !head.hasRemaining() && Arrays.equals(head.array(), UTF8_BOM);
        return hasBom ? UTF8_BOM.length : 0;
    }

    /**
     * Open-addressing table from campaign-id bytes to stats, so a cache hit allocates nothing. A {@code String}
     * is built only the first time a campaign is seen in this chunk.
     */
    private static final class CampaignTable {

        private static final int INITIAL_CAPACITY = 64;

        private final Map<String, CampaignStats> statsById = new HashMap<>();
        private byte[][] keys = new byte[INITIAL_CAPACITY][];
        private CampaignStats[] values = new CampaignStats[INITIAL_CAPACITY];
        private int size;

        CampaignStats statsFor(byte[] buf, int start, int end) {
            int mask = keys.length - 1;
            int slot = hash(buf, start, end) & mask;
            while (true) {
                byte[] key = keys[slot];
                if (key == null) {
                    return insert(buf, start, end, slot);
                }
                if (Arrays.equals(key, 0, key.length, buf, start, end)) {
                    return values[slot];
                }
                slot = (slot + 1) & mask;
            }
        }

        Map<String, CampaignStats> statsById() {
            return statsById;
        }

        private CampaignStats insert(byte[] buf, int start, int end, int slot) {
            byte[] key = Arrays.copyOfRange(buf, start, end);
            CampaignStats stats = statsById.computeIfAbsent(
                    new String(key, StandardCharsets.UTF_8), id -> new CampaignStats());
            keys[slot] = key;
            values[slot] = stats;
            size++;
            if (size * 2 > keys.length) {
                grow();
            }
            return stats;
        }

        private void grow() {
            byte[][] oldKeys = keys;
            CampaignStats[] oldValues = values;
            keys = new byte[oldKeys.length * 2][];
            values = new CampaignStats[oldKeys.length * 2];
            int mask = keys.length - 1;
            for (int i = 0; i < oldKeys.length; i++) {
                byte[] key = oldKeys[i];
                if (key != null) {
                    int slot = hash(key, 0, key.length) & mask;
                    while (keys[slot] != null) {
                        slot = (slot + 1) & mask;
                    }
                    keys[slot] = key;
                    values[slot] = oldValues[i];
                }
            }
        }

        /** FNV-1a with a final spread of the high bits. */
        private static int hash(byte[] buf, int start, int end) {
            int h = 0x811C9DC5;
            for (int i = start; i < end; i++) {
                h ^= buf[i] & 0xFF;
                h *= 0x01000193;
            }
            return h ^ (h >>> 16);
        }
    }
}
