package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CampaignMetricsTest {

    private static CampaignMetrics metrics(long impressions, long clicks, long spendCents, long conversions) {
        return new CampaignMetrics("C", impressions, clicks, spendCents, conversions);
    }

    @ParameterizedTest(name = "{0}/{1} -> {2}")
    @CsvSource({
        "1, 20000, 0.0001",
        "1, 20001, 0.0000",
        "3, 20000, 0.0002",
        "6250, 125000, 0.0500",
        "1, 3, 0.3333",
        "2, 3, 0.6667",
        "0, 5, 0.0000",
        "7, 7, 1.0000",
        "9, 5, 1.8000"
    })
    void roundsCtrHalfUpToFourDecimals(long clicks, long impressions, String expected) {
        assertEquals(expected, metrics(impressions, clicks, 0, 0).ctrText());
    }

    @ParameterizedTest(name = "{0} cents / {1} -> {2}")
    @CsvSource({
        "1, 2, 0.01",
        "1, 3, 0.00",
        "5, 2, 0.03",
        "1250050, 625, 20.00",
        "2000, 1, 20.00",
        "100, 3, 0.33",
        "200, 3, 0.67"
    })
    void roundsCpaHalfUpToTwoDecimals(long spendCents, long conversions, String expected) {
        assertEquals(expected, metrics(1, 0, spendCents, conversions).cpaText());
    }

    @ParameterizedTest(name = "{0} cents -> {1}")
    @CsvSource({
        "0, 0.00",
        "5, 0.05",
        "50, 0.50",
        "1250050, 12500.50",
        "999999999999999999, 9999999999999999.99"
    })
    void formatsSpendWithTwoDecimalsAndNoExponent(long spendCents, String expected) {
        assertEquals(expected, metrics(1, 0, spendCents, 1).spendText());
    }

    @Test
    void formatsLargeRatiosWithoutScientificNotation() {
        CampaignMetrics big = metrics(1, Long.MAX_VALUE, Long.MAX_VALUE, 1);

        assertEquals("9223372036854775807.0000", big.ctrText());
        assertEquals("92233720368547758.07", big.cpaText());
    }

    @Test
    void ctrIsUndefinedWithoutImpressions() {
        CampaignMetrics noImpressions = metrics(0, 0, 100, 1);

        assertFalse(noImpressions.hasCtr());
        assertEquals("", noImpressions.ctrText());
    }

    @Test
    void cpaIsUndefinedWithoutConversions() {
        CampaignMetrics noConversions = metrics(100, 5, 100, 0);

        assertFalse(noConversions.hasCpa());
        assertEquals("", noConversions.cpaText());
    }

    @Test
    void ranksCtrExactlyWhenRoundedValuesTie() {
        CampaignMetrics oneThird = metrics(3, 1, 0, 0);
        CampaignMetrics justBelow = metrics(10_000, 3_333, 0, 0);

        assertEquals(oneThird.ctrText(), justBelow.ctrText());
        assertTrue(CampaignMetrics.compareCtr(oneThird, justBelow) > 0);
        assertTrue(CampaignMetrics.compareCtr(justBelow, oneThird) < 0);
    }

    @Test
    void ranksCpaExactlyWhenRoundedValuesTie() {
        CampaignMetrics cheaper = metrics(1, 0, 1_000, 3);
        CampaignMetrics dearer = metrics(1, 0, 3_334, 10);

        assertEquals(cheaper.cpaText(), dearer.cpaText());
        assertTrue(CampaignMetrics.compareCpa(cheaper, dearer) < 0);
    }

    @Test
    void treatsEquivalentFractionsAsEqual() {
        assertEquals(0, CampaignMetrics.compareFractions(1, 2, 2, 4));
        assertEquals(0, CampaignMetrics.compareFractions(0, 7, 0, 3));
    }

    @Test
    void comparesFractionsWhoseCrossProductsExceed64Bits() {
        long max = Long.MAX_VALUE;

        assertTrue(CampaignMetrics.compareFractions(max - 1, max - 2, max, max - 1) > 0);
        assertTrue(CampaignMetrics.compareFractions(max, max - 1, max - 1, max - 2) < 0);
        assertEquals(0, CampaignMetrics.compareFractions(max, max, 1, 1));
    }

    @Test
    void agreesWithBigIntegerOnRandomLargeFractions() {
        SplittableRandom random = new SplittableRandom(20251210);
        for (int i = 0; i < 10_000; i++) {
            long n1 = random.nextLong(Long.MAX_VALUE);
            long d1 = random.nextLong(1, Long.MAX_VALUE);
            long n2 = random.nextLong(Long.MAX_VALUE);
            long d2 = random.nextLong(1, Long.MAX_VALUE);
            int expected = BigInteger.valueOf(n1).multiply(BigInteger.valueOf(d2))
                    .compareTo(BigInteger.valueOf(n2).multiply(BigInteger.valueOf(d1)));

            assertEquals(expected, Integer.signum(CampaignMetrics.compareFractions(n1, d1, n2, d2)),
                    n1 + "/" + d1 + " vs " + n2 + "/" + d2);
        }
    }

    @Test
    void copiesTotalsFromStats() {
        CampaignStats stats = new CampaignStats();
        stats.add(10, 2, 300, 1);

        assertEquals(new CampaignMetrics("X", 10, 2, 300, 1), CampaignMetrics.of("X", stats));
    }
}
