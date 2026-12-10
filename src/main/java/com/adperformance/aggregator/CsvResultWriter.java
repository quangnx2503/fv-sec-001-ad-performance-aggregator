package com.adperformance.aggregator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Writes the ranking files: UTF-8 without BOM, {@code \n} line endings, existing files overwritten. */
final class CsvResultWriter {

    static final String HEADER =
            "campaign_id,total_impressions,total_clicks,total_spend,total_conversions,CTR,CPA";
    static final String CTR_FILE = "top10_ctr.csv";
    static final String CPA_FILE = "top10_cpa.csv";

    private CsvResultWriter() {
    }

    static void write(Path outputDir, List<CampaignMetrics> topCtr, List<CampaignMetrics> topCpa)
            throws IOException {
        Files.createDirectories(outputDir);
        Files.writeString(outputDir.resolve(CTR_FILE), render(topCtr), StandardCharsets.UTF_8);
        Files.writeString(outputDir.resolve(CPA_FILE), render(topCpa), StandardCharsets.UTF_8);
    }

    static String render(List<CampaignMetrics> rows) {
        StringBuilder csv = new StringBuilder(HEADER).append('\n');
        for (CampaignMetrics row : rows) {
            csv.append(row.campaignId()).append(',')
                    .append(row.impressions()).append(',')
                    .append(row.clicks()).append(',')
                    .append(row.spendText()).append(',')
                    .append(row.conversions()).append(',')
                    .append(row.ctrText()).append(',')
                    .append(row.cpaText()).append('\n');
        }
        return csv.toString();
    }
}
