# Domain Metrics Rules

Source of truth: `doc/README.md`. The decisions below were agreed with the user and apply to all code and tests.

## Aggregation per `campaign_id`
- `total_impressions`, `total_clicks` and `total_conversions` are `long` sums.
- `total_spend` is the `long` sum of cents. It is written as `cents / 100` with exactly 2 decimals.
- The `date` column is checked loosely (non-empty, length 10) and not used. Duplicate (campaign, date) rows are summed.
- `campaign_id` is used exactly as written after trimming. It is case-sensitive.

## Metrics
- `CTR = total_clicks / total_impressions`. When `total_impressions == 0`, CTR is **undefined**: write an empty
  field and leave the campaign **out of** the CTR ranking.
- `CPA = total_spend / total_conversions`. When `total_conversions == 0`, CPA is **null**: write an empty
  field and leave the campaign **out of** the CPA ranking.
- Rank on **exact** values, never on rounded ones:
  - CTR: compare `c1 * i2` with `c2 * i1` using `Math.multiplyHigh`, a BigInteger fallback, or an exact `BigDecimal`.
  - CPA: compare `s1 * v2` with `s2 * v1` the same way, where `s` is spend in cents and `v` is conversions.

## Rankings
- `top10_ctr.csv`: CTR **descending**, ties broken by `campaign_id` ascending.
- `top10_cpa.csv`: CPA **ascending**, ties broken by `campaign_id` ascending.
- With fewer than 10 eligible campaigns, write every eligible one. An empty ranking still writes the header.

## Output CSV format (both files, identical columns)
```
campaign_id,total_impressions,total_clicks,total_spend,total_conversions,CTR,CPA
```
- Rounding is `RoundingMode.HALF_UP` everywhere.
- `total_spend` uses scale 2 (`12500.50`). `CTR` uses scale 4 (`0.0500`). `CPA` uses scale 2 (`20.00`).
- Integers are written plainly: no thousands separators, no scientific notation (use `toPlainString()`).
- Locale-independent: always write `.` as the decimal separator. Never format with the default locale.
- Line ending is `\n`. Encoding is UTF-8. There is no BOM and no trailing blank line beyond the final `\n`.
- The output directory is created if missing. Existing result files are overwritten.

## Sanity
- `clicks > impressions` or `conversions > clicks` on one row is not rejected (the brief does not forbid it),
  but such rows are counted separately in `ParseReport` as anomalies.
