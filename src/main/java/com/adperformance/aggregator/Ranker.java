package com.adperformance.aggregator;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** Builds the two top-N rankings: exact order first, then {@code campaign_id} ascending to break ties. */
final class Ranker {

    static final int TOP_N = 10;

    private static final Comparator<CampaignMetrics> HIGHEST_CTR_FIRST =
            ((Comparator<CampaignMetrics>) (a, b) -> CampaignMetrics.compareCtr(b, a))
                    .thenComparing(CampaignMetrics::campaignId);

    private static final Comparator<CampaignMetrics> LOWEST_CPA_FIRST =
            ((Comparator<CampaignMetrics>) CampaignMetrics::compareCpa)
                    .thenComparing(CampaignMetrics::campaignId);

    private Ranker() {
    }

    /** Campaigns with impressions, by CTR descending. */
    static List<CampaignMetrics> topByCtr(Collection<CampaignMetrics> campaigns, int limit) {
        return campaigns.stream()
                .filter(CampaignMetrics::hasCtr)
                .sorted(HIGHEST_CTR_FIRST)
                .limit(limit)
                .toList();
    }

    /** Campaigns with conversions, by CPA ascending. */
    static List<CampaignMetrics> topByCpa(Collection<CampaignMetrics> campaigns, int limit) {
        return campaigns.stream()
                .filter(CampaignMetrics::hasCpa)
                .sorted(LOWEST_CPA_FIRST)
                .limit(limit)
                .toList();
    }
}
