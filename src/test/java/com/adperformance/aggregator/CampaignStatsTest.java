package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CampaignStatsTest {

    @Test
    void sumsEveryAddedRow() {
        CampaignStats stats = new CampaignStats();
        stats.add(100, 10, 1550, 2);
        stats.add(50, 5, 25, 1);

        assertEquals(150, stats.impressions());
        assertEquals(15, stats.clicks());
        assertEquals(1575, stats.spendCents());
        assertEquals(3, stats.conversions());
    }

    @Test
    void mergeAddsOtherTotals() {
        CampaignStats total = new CampaignStats();
        total.add(1, 2, 3, 4);
        CampaignStats other = new CampaignStats();
        other.add(10, 20, 30, 40);

        total.merge(other);

        assertEquals(11, total.impressions());
        assertEquals(22, total.clicks());
        assertEquals(33, total.spendCents());
        assertEquals(44, total.conversions());
    }

    @Test
    void keepsTotalsBeyondIntegerRange() {
        CampaignStats stats = new CampaignStats();
        stats.add(Integer.MAX_VALUE, 0, Integer.MAX_VALUE, 0);
        stats.add(Integer.MAX_VALUE, 0, Integer.MAX_VALUE, 0);

        assertEquals(2L * Integer.MAX_VALUE, stats.impressions());
        assertEquals(2L * Integer.MAX_VALUE, stats.spendCents());
    }

    @Test
    void addDetectsOverflowNearLongMax() {
        CampaignStats stats = new CampaignStats();
        stats.add(0, 0, Long.MAX_VALUE - 1, 0);

        assertThrows(ArithmeticException.class, () -> stats.add(0, 0, 2, 0));
    }

    @Test
    void mergeDetectsOverflowNearLongMax() {
        CampaignStats total = new CampaignStats();
        total.add(Long.MAX_VALUE, 0, 0, 0);
        CampaignStats other = new CampaignStats();
        other.add(1, 0, 0, 0);

        assertThrows(ArithmeticException.class, () -> total.merge(other));
    }
}
