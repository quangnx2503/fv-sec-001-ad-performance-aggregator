package com.adperformance.aggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RankerTest {

    private static CampaignMetrics campaign(String id, long impressions, long clicks, long spendCents,
            long conversions) {
        return new CampaignMetrics(id, impressions, clicks, spendCents, conversions);
    }

    private static List<String> ids(List<CampaignMetrics> ranking) {
        return ranking.stream().map(CampaignMetrics::campaignId).toList();
    }

    @Test
    void ordersByCtrDescending() {
        List<CampaignMetrics> all = List.of(
                campaign("LOW", 1000, 10, 0, 0),
                campaign("HIGH", 1000, 90, 0, 0),
                campaign("MID", 1000, 50, 0, 0));

        assertEquals(List.of("HIGH", "MID", "LOW"), ids(Ranker.topByCtr(all, Ranker.TOP_N)));
    }

    @Test
    void ordersByCpaAscending() {
        List<CampaignMetrics> all = List.of(
                campaign("DEAR", 1, 0, 9000, 1),
                campaign("CHEAP", 1, 0, 1000, 1),
                campaign("MID", 1, 0, 5000, 1));

        assertEquals(List.of("CHEAP", "MID", "DEAR"), ids(Ranker.topByCpa(all, Ranker.TOP_N)));
    }

    @Test
    void excludesCampaignsWithoutImpressionsFromCtrRanking() {
        List<CampaignMetrics> all = List.of(
                campaign("NO_IMPRESSIONS", 0, 0, 100, 1),
                campaign("A", 100, 1, 100, 1));

        assertEquals(List.of("A"), ids(Ranker.topByCtr(all, Ranker.TOP_N)));
        assertEquals(List.of("A", "NO_IMPRESSIONS"), ids(Ranker.topByCpa(all, Ranker.TOP_N)));
    }

    @Test
    void excludesCampaignsWithoutConversionsFromCpaRanking() {
        List<CampaignMetrics> all = List.of(
                campaign("NO_CONVERSIONS", 100, 50, 100, 0),
                campaign("A", 100, 1, 100, 1));

        assertEquals(List.of("A"), ids(Ranker.topByCpa(all, Ranker.TOP_N)));
        assertEquals(List.of("NO_CONVERSIONS", "A"), ids(Ranker.topByCtr(all, Ranker.TOP_N)));
    }

    @Test
    void breaksCtrTiesByCampaignIdAscending() {
        List<CampaignMetrics> all = List.of(
                campaign("C", 200, 10, 0, 0),
                campaign("A", 100, 5, 0, 0),
                campaign("B", 400, 20, 0, 0));

        assertEquals(List.of("A", "B", "C"), ids(Ranker.topByCtr(all, Ranker.TOP_N)));
    }

    @Test
    void breaksCpaTiesByCampaignIdAscending() {
        List<CampaignMetrics> all = List.of(
                campaign("Z", 1, 0, 600, 3),
                campaign("M", 1, 0, 200, 1),
                campaign("A", 1, 0, 400, 2));

        assertEquals(List.of("A", "M", "Z"), ids(Ranker.topByCpa(all, Ranker.TOP_N)));
    }

    @Test
    void ranksByExactValueWhenRoundedValuesTie() {
        List<CampaignMetrics> all = List.of(
                campaign("A_ROUNDED_ONLY", 10_000, 3_333, 3_334, 10),
                campaign("B_EXACT_THIRD", 3, 1, 1_000, 3));

        assertEquals(List.of("B_EXACT_THIRD", "A_ROUNDED_ONLY"), ids(Ranker.topByCtr(all, Ranker.TOP_N)));
        assertEquals(List.of("B_EXACT_THIRD", "A_ROUNDED_ONLY"), ids(Ranker.topByCpa(all, Ranker.TOP_N)));
    }

    @Test
    void returnsAllEligibleWhenFewerThanLimit() {
        List<CampaignMetrics> all = List.of(campaign("A", 10, 1, 100, 1), campaign("B", 10, 2, 50, 1));

        assertEquals(2, Ranker.topByCtr(all, Ranker.TOP_N).size());
        assertEquals(2, Ranker.topByCpa(all, Ranker.TOP_N).size());
    }

    @Test
    void keepsOnlyTheTopTen() {
        List<CampaignMetrics> all = new ArrayList<>();
        for (int i = 1; i <= 15; i++) {
            all.add(campaign(String.format("C%02d", i), 1000, i, 100L * i, 16 - i));
        }

        assertEquals(List.of("C15", "C14", "C13", "C12", "C11", "C10", "C09", "C08", "C07", "C06"),
                ids(Ranker.topByCtr(all, Ranker.TOP_N)));
        assertEquals(List.of("C01", "C02", "C03", "C04", "C05", "C06", "C07", "C08", "C09", "C10"),
                ids(Ranker.topByCpa(all, Ranker.TOP_N)));
    }

    @Test
    void returnsEmptyRankingsForNoCampaigns() {
        assertTrue(Ranker.topByCtr(List.of(), Ranker.TOP_N).isEmpty());
        assertTrue(Ranker.topByCpa(List.of(campaign("A", 0, 0, 0, 0)), Ranker.TOP_N).isEmpty());
    }
}
