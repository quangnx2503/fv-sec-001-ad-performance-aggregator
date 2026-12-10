package com.adperformance.aggregator;

/**
 * Mutable running totals for one campaign. All sums use {@link Math#addExact} so an overflow fails
 * loudly instead of wrapping.
 */
final class CampaignStats {

    private long impressions;
    private long clicks;
    private long spendCents;
    private long conversions;

    void add(long impressionsDelta, long clicksDelta, long spendCentsDelta, long conversionsDelta) {
        impressions = Math.addExact(impressions, impressionsDelta);
        clicks = Math.addExact(clicks, clicksDelta);
        spendCents = Math.addExact(spendCents, spendCentsDelta);
        conversions = Math.addExact(conversions, conversionsDelta);
    }

    void merge(CampaignStats other) {
        add(other.impressions, other.clicks, other.spendCents, other.conversions);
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
}
