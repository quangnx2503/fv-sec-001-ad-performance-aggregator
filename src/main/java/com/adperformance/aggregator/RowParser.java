package com.adperformance.aggregator;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Allocation-free parser for one CSV line held in a byte array. Columns:
 * {@code campaign_id,date,impressions,clicks,spend,conversions}.
 *
 * <p>A successful {@link #parse} leaves the parsed values in this instance's fields until the next call,
 * so one instance belongs to one worker thread. Bad data never throws: {@code parse} returns {@code false}.
 */
final class RowParser {

    static final byte[] HEADER_BYTES =
            "campaign_id,date,impressions,clicks,spend,conversions".getBytes(StandardCharsets.US_ASCII);

    private static final int FIELD_COUNT = 6;
    private static final int CAMPAIGN = 0;
    private static final int DATE = 1;
    private static final int IMPRESSIONS = 2;
    private static final int CLICKS = 3;
    private static final int SPEND = 4;
    private static final int CONVERSIONS = 5;

    private static final int DATE_LENGTH = 10;
    /** 18 decimal digits always fit in a {@code long}. */
    private static final int MAX_COUNT_DIGITS = 18;
    /** 16 integer digits times 100 cents still fit in a {@code long}. */
    private static final int MAX_SPEND_INTEGER_DIGITS = 16;
    private static final int MAX_SPEND_FRACTION_DIGITS = 2;
    private static final long INVALID = -1;

    private final int[] fieldStart = new int[FIELD_COUNT];
    private final int[] fieldEnd = new int[FIELD_COUNT];

    private int keyStart;
    private int keyEnd;
    private long impressions;
    private long clicks;
    private long spendCents;
    private long conversions;

    /**
     * Parses {@code buf[start, end)}, where {@code end} excludes the {@code \n}. A trailing {@code \r} is
     * ignored and every field is trimmed of spaces and tabs.
     *
     * @return {@code true} if the line is a valid data row
     */
    boolean parse(byte[] buf, int start, int end) {
        if (!splitFields(buf, start, withoutCarriageReturn(buf, start, end))) {
            return false;
        }
        trimFields(buf);
        if (fieldStart[CAMPAIGN] == fieldEnd[CAMPAIGN]
                || fieldEnd[DATE] - fieldStart[DATE] != DATE_LENGTH) {
            return false;
        }
        long parsedImpressions = parseCount(buf, IMPRESSIONS);
        long parsedClicks = parseCount(buf, CLICKS);
        long parsedConversions = parseCount(buf, CONVERSIONS);
        long parsedSpendCents = parseSpendCents(buf, fieldStart[SPEND], fieldEnd[SPEND]);
        if (parsedImpressions == INVALID || parsedClicks == INVALID
                || parsedConversions == INVALID || parsedSpendCents == INVALID) {
            return false;
        }
        keyStart = fieldStart[CAMPAIGN];
        keyEnd = fieldEnd[CAMPAIGN];
        impressions = parsedImpressions;
        clicks = parsedClicks;
        spendCents = parsedSpendCents;
        conversions = parsedConversions;
        return true;
    }

    /** Returns whether {@code buf[start, end)} (ignoring a trailing {@code \r}) is exactly the CSV header. */
    static boolean isHeader(byte[] buf, int start, int end) {
        return Arrays.equals(buf, start, withoutCarriageReturn(buf, start, end),
                HEADER_BYTES, 0, HEADER_BYTES.length);
    }

    int keyStart() {
        return keyStart;
    }

    int keyEnd() {
        return keyEnd;
    }

    long impressions() {
        return impressions;
    }

    long clicks() {
        return clicks;
    }

    long spendCents() {
        return spendCents;
    }

    long conversions() {
        return conversions;
    }

    private static int withoutCarriageReturn(byte[] buf, int start, int end) {
        return end > start && buf[end - 1] == '\r' ? end - 1 : end;
    }

    /** Records the field bounds; fails on a quote or on a column count other than six. */
    private boolean splitFields(byte[] buf, int start, int end) {
        int field = 0;
        fieldStart[0] = start;
        for (int i = start; i < end; i++) {
            byte b = buf[i];
            if (b == ',') {
                if (field == FIELD_COUNT - 1) {
                    return false;
                }
                fieldEnd[field] = i;
                fieldStart[++field] = i + 1;
            } else if (b == '"') {
                return false;
            }
        }
        if (field != FIELD_COUNT - 1) {
            return false;
        }
        fieldEnd[field] = end;
        return true;
    }

    private void trimFields(byte[] buf) {
        for (int f = 0; f < FIELD_COUNT; f++) {
            int s = fieldStart[f];
            int e = fieldEnd[f];
            while (s < e && isBlank(buf[s])) {
                s++;
            }
            while (e > s && isBlank(buf[e - 1])) {
                e--;
            }
            fieldStart[f] = s;
            fieldEnd[f] = e;
        }
    }

    private static boolean isBlank(byte b) {
        return b == ' ' || b == '\t';
    }

    private long parseCount(byte[] buf, int field) {
        int s = fieldStart[field];
        int e = fieldEnd[field];
        if (s == e || e - s > MAX_COUNT_DIGITS) {
            return INVALID;
        }
        long value = 0;
        for (int i = s; i < e; i++) {
            int digit = buf[i] - '0';
            if (digit < 0 || digit > 9) {
                return INVALID;
            }
            value = value * 10 + digit;
        }
        return value;
    }

    /** Parses {@code digits+ ['.' digits{0,2}]} into whole cents. */
    private static long parseSpendCents(byte[] buf, int s, int e) {
        long whole = 0;
        int i = s;
        while (i < e && buf[i] != '.') {
            int digit = buf[i] - '0';
            if (digit < 0 || digit > 9) {
                return INVALID;
            }
            whole = whole * 10 + digit;
            i++;
        }
        int integerDigits = i - s;
        if (integerDigits == 0 || integerDigits > MAX_SPEND_INTEGER_DIGITS) {
            return INVALID;
        }
        long cents = whole * 100;
        if (i == e) {
            return cents;
        }
        int fractionStart = i + 1;
        int fractionDigits = e - fractionStart;
        if (fractionDigits > MAX_SPEND_FRACTION_DIGITS) {
            return INVALID;
        }
        long scale = 10;
        for (int j = fractionStart; j < e; j++) {
            int digit = buf[j] - '0';
            if (digit < 0 || digit > 9) {
                return INVALID;
            }
            cents += digit * scale;
            scale /= 10;
        }
        return cents;
    }
}
