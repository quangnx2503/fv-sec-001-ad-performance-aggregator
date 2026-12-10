package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RowParserTest {

    private final RowParser parser = new RowParser();
    private byte[] lastLine;

    private boolean parse(String line) {
        lastLine = line.getBytes(StandardCharsets.UTF_8);
        return parser.parse(lastLine, 0, lastLine.length);
    }

    private String parsedCampaign() {
        return new String(lastLine, parser.keyStart(), parser.keyEnd() - parser.keyStart(), StandardCharsets.UTF_8);
    }

    @Test
    void parsesValidRow() {
        assertTrue(parse("CMP001,2025-01-01,12000,300,45.50,12"));
        assertEquals("CMP001", parsedCampaign());
        assertEquals(12000, parser.impressions());
        assertEquals(300, parser.clicks());
        assertEquals(4550, parser.spendCents());
        assertEquals(12, parser.conversions());
    }

    @Test
    void ignoresTrailingCarriageReturnOfCrlfLine() {
        assertTrue(parse("CMP001,2025-01-01,10,2,3.25,1\r"));
        assertEquals(1, parser.conversions());
        assertEquals(325, parser.spendCents());
    }

    @Test
    void parsesLfLineWithoutCarriageReturn() {
        assertTrue(parse("CMP001,2025-01-01,10,2,3.25,1"));
        assertEquals(1, parser.conversions());
    }

    @Test
    void parsesOnlyTheGivenSliceOfTheBuffer() {
        byte[] buf = "xxCMP9,2025-01-01,1,1,1,1\r\nyy".getBytes(StandardCharsets.US_ASCII);
        int newline = new String(buf, StandardCharsets.US_ASCII).indexOf('\n');
        assertTrue(parser.parse(buf, 2, newline));
        assertEquals(2, parser.keyStart());
        assertEquals(6, parser.keyEnd());
    }

    @ParameterizedTest(name = "spend \"{0}\" -> {1} cents")
    @CsvSource({
        "5, 500",
        "5.5, 550",
        "5.55, 555",
        "5., 500",
        "0.05, 5",
        "0, 0",
        "4976.81, 497681",
        "9999999999999999.99, 999999999999999999"
    })
    void parsesSpendAsWholeCents(String spend, long expectedCents) {
        assertTrue(parse("C,2025-01-01,1,1," + spend + ",1"));
        assertEquals(expectedCents, parser.spendCents());
    }

    @ParameterizedTest(name = "spend \"{0}\" rejected")
    @ValueSource(strings = {"5.555", "1e3", "-5", "+5", ".5", "5..5", "5.5.5", "abc", "", " ", "5 5",
        "10000000000000000"})
    void rejectsInvalidSpend(String spend) {
        assertFalse(parse("C,2025-01-01,1,1," + spend + ",1"));
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" rejected")
    @ValueSource(strings = {
        "",
        "\r",
        "   ",
        "C,2025-01-01,1,1,1",
        "C,2025-01-01,1,1,1,1,1",
        "C,2025-01-01,1,1,1,1,",
        ",2025-01-01,1,1,1,1",
        "  ,2025-01-01,1,1,1,1",
        "C,,1,1,1,1",
        "C,2025-1-1,1,1,1,1",
        "C,2025-01-011,1,1,1,1",
        "C,2025-01-01,,1,1,1",
        "C,2025-01-01,1,,1,1",
        "C,2025-01-01,1,1,1,",
        "C,2025-01-01,abc,1,1,1",
        "C,2025-01-01,1,x1,1,1",
        "C,2025-01-01,1,1,1,1.0",
        "C,2025-01-01,-1,1,1,1",
        "C,2025-01-01,1,-1,1,1",
        "C,2025-01-01,1,1,1,-1",
        "C,2025-01-01,+1,1,1,1",
        "C,2025-01-01,1 0,1,1,1",
        "\"C\",2025-01-01,1,1,1,1",
        "C,\"2025-01-01\",1,1,1,1",
        "\"C,D\",2025-01-01,1,1,1,1",
        "C,2025-01-01,1000000000000000000,1,1,1",
        "campaign_id,date,impressions,clicks,spend,conversions"
    })
    void rejectsMalformedRow(String line) {
        assertFalse(parse(line));
    }

    @Test
    void acceptsEighteenDigitCount() {
        assertTrue(parse("C,2025-01-01,999999999999999999,1,1,1"));
        assertEquals(999_999_999_999_999_999L, parser.impressions());
    }

    @Test
    void trimsSpacesAndTabsAroundEveryField() {
        assertTrue(parse(" \tCMP007 , 2025-01-01 ,\t100 , 5\t, 1.50 , 2 \r"));
        assertEquals("CMP007", parsedCampaign());
        assertEquals(100, parser.impressions());
        assertEquals(5, parser.clicks());
        assertEquals(150, parser.spendCents());
        assertEquals(2, parser.conversions());
    }

    @Test
    void keepsCampaignIdCaseAndInnerSpaces() {
        assertTrue(parse("cmp 01,2025-01-01,1,1,1,1"));
        assertEquals("cmp 01", parsedCampaign());
    }

    @Test
    void acceptsRowWithMoreClicksThanImpressions() {
        assertTrue(parse("C,2025-01-01,5,9,1,9"));
        assertEquals(9, parser.clicks());
    }

    @Test
    void keepsPreviousValuesUntouchedWhenRowIsMalformed() {
        assertTrue(parse("C,2025-01-01,7,3,1,1"));
        assertFalse(parse("C,2025-01-01,8,x,1,1"));
        assertEquals(7, parser.impressions());
    }

    @ParameterizedTest(name = "header \"{0}\" recognised")
    @ValueSource(strings = {
        "campaign_id,date,impressions,clicks,spend,conversions",
        "campaign_id,date,impressions,clicks,spend,conversions\r"
    })
    void recognisesExactHeader(String line) {
        byte[] bytes = line.getBytes(StandardCharsets.US_ASCII);
        assertTrue(RowParser.isHeader(bytes, 0, bytes.length));
    }

    @ParameterizedTest(name = "\"{0}\" is not the header")
    @ValueSource(strings = {
        "Campaign_id,date,impressions,clicks,spend,conversions",
        "campaign_id,date,impressions,clicks,spend",
        " campaign_id,date,impressions,clicks,spend,conversions",
        "CMP001,2025-01-01,1,1,1,1",
        ""
    })
    void rejectsAnythingButTheExactHeader(String line) {
        byte[] bytes = line.getBytes(StandardCharsets.US_ASCII);
        assertFalse(RowParser.isHeader(bytes, 0, bytes.length));
    }
}
