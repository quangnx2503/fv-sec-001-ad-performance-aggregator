package com.adperformance.aggregator;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Final totals of one campaign, plus exact metric comparison and output formatting.
 *
 * <p>Ranking never uses rounded values: CTR and CPA are compared as exact fractions with 128-bit cross
 * products. {@link BigDecimal} is used only to format the few rows that are written out.
 */
record CampaignMetrics(String campaignId, long impressions, long clicks, long spendCents, long conversions) {

    private static final int CTR_SCALE = 4;
    private static final int MONEY_SCALE = 2;

    static CampaignMetrics of(String campaignId, CampaignStats stats) {
        return new CampaignMetrics(campaignId, stats.impressions(), stats.clicks(), stats.spendCents(),
                stats.conversions());
    }

    /** CTR is defined only when there was at least one impression. */
    boolean hasCtr() {
        return impressions > 0;
    }

    /** CPA is defined only when there was at least one conversion. */
    boolean hasCpa() {
        return conversions > 0;
    }

    /** Compares exact CTR ({@code clicks / impressions}); both campaigns must have a CTR. */
    static int compareCtr(CampaignMetrics a, CampaignMetrics b) {
        return compareFractions(a.clicks, a.impressions, b.clicks, b.impressions);
    }

    /** Compares exact CPA ({@code spendCents / conversions}); both campaigns must have a CPA. */
    static int compareCpa(CampaignMetrics a, CampaignMetrics b) {
        return compareFractions(a.spendCents, a.conversions, b.spendCents, b.conversions);
    }

    /**
     * Compares {@code n1/d1} with {@code n2/d2} exactly by comparing {@code n1*d2} with {@code n2*d1} as
     * 128-bit products. All arguments must be non-negative and both denominators positive.
     */
    static int compareFractions(long n1, long d1, long n2, long d2) {
        long high1 = Math.multiplyHigh(n1, d2);
        long high2 = Math.multiplyHigh(n2, d1);
        if (high1 != high2) {
            return Long.compare(high1, high2);
        }
        return Long.compareUnsigned(n1 * d2, n2 * d1);
    }

    String spendText() {
        return BigDecimal.valueOf(spendCents, MONEY_SCALE).toPlainString();
    }

    /** CTR rounded HALF_UP to 4 decimals, or an empty string when undefined. */
    String ctrText() {
        if (!hasCtr()) {
            return "";
        }
        return BigDecimal.valueOf(clicks)
                .divide(BigDecimal.valueOf(impressions), CTR_SCALE, RoundingMode.HALF_UP)
                .toPlainString();
    }

    /** CPA rounded HALF_UP to 2 decimals, or an empty string when undefined. */
    String cpaText() {
        if (!hasCpa()) {
            return "";
        }
        return BigDecimal.valueOf(spendCents, MONEY_SCALE)
                .divide(BigDecimal.valueOf(conversions), MONEY_SCALE, RoundingMode.HALF_UP)
                .toPlainString();
    }
}
