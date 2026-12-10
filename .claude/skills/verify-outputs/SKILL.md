---
name: verify-outputs
description: Validate results/top10_ctr.csv and results/top10_cpa.csv against the agreed format, sorting, rounding and edge-case rules, check that single-threaded and parallel runs produce byte-identical output, and optionally cross-check values against /profile-dataset totals. Use it after any change to parsing, aggregation, ranking or output.
---

# Verify Outputs

Rules come from `.claude/rules/domain-metrics.md`. Report every check as PASS or FAIL with evidence.

## Steps
1. Build and run, with the JDK set as described in CLAUDE.md:
   ```bash
   ./mvnw -q clean package -DskipTests
   java -Xmx256m -jar target/ad-aggregator.jar --input data/ad_data.csv --output "$TMPDIR/out_par"
   java -Xmx256m -jar target/ad-aggregator.jar --input data/ad_data.csv --output "$TMPDIR/out_seq" --threads 1
   ```
2. **Parity:** `cmp` each file in `out_par` against `out_seq`. The files must be byte-identical.
3. **Format checks** on each file (run them with awk or a short script; do not eyeball):
   - Line 1 is exactly `campaign_id,total_impressions,total_clicks,total_spend,total_conversions,CTR,CPA`.
   - There are at most 10 data rows and every row has 7 fields.
   - Integers match `^[0-9]+$`, spend and CPA match `^[0-9]+\.[0-9]{2}$`, CTR matches `^[0-9]+\.[0-9]{4}$` (or is empty where allowed).
   - No `E`/`e` notation, no `,` used as a decimal separator, no BOM, LF line endings, and the file ends with a single `\n`.
   - `campaign_id` values are unique within the file.
4. **Semantic checks:**
   - Recompute CTR as `clicks/impressions` and CPA as `spend/conversions` from each row's totals with HALF_UP rounding.
     They must match the printed values.
   - `top10_ctr.csv`: CTR is non-increasing, and rows with equal CTR are in `campaign_id` ascending order. No row has
     impressions = 0. CPA is empty only where conversions = 0.
   - `top10_cpa.csv`: CPA is non-decreasing, ties are broken by `campaign_id` ascending, no row has conversions = 0,
     and no CPA is empty.
   - Exact-rank check: when two neighbouring rows show the same rounded value, compare the exact cross-products
     to confirm the order.
5. **Cross-check (optional, recommended):**
   - If a `/profile-dataset` totals file exists, or after running that skill, compare every row's totals with the awk totals.
   - Independently compute the expected top 10 from the awk totals, and confirm the same campaign set and order.
6. **Committed copies:** if `results/` exists, diff it against the fresh output. Flag any stale result files.
7. Print a PASS/FAIL checklist. On FAIL, show the offending lines and the rule that was violated. Do not
   "fix" output files by hand; the fix belongs in code with a regression test.
