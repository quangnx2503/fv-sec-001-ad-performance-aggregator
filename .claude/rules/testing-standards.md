---
paths:
  - "src/test/**"
---

# Testing Standards

- JUnit 5 (`org.junit.jupiter`) only. Use `@TempDir` for files and `@ParameterizedTest` for parser tables.
- Mirror the main package layout. Name test classes `<ClassUnderTest>Test`, and name integration tests `*IT` or
  place them in a nested `EndToEnd` class.
- Tests are deterministic and fast (the whole suite runs in under about 10 s). **Never** read `data/ad_data.csv` in tests.
  Generate fixtures in code or keep small files under `src/test/resources/`.
- Use one behaviour per test and descriptive names: `parsesSpendWithOneDecimalAsCents()`.

## Mandatory unit coverage
- **RowParser:**
  - valid row
  - CRLF and LF endings
  - spend written as `5`, `5.5` and `5.55`
  - spend `5.555` and `1e3` rejected
  - empty field, non-numeric value, negative value, wrong column count, quoted field
  - whitespace trimming
  - header line skipped
- **ChunkSplitter:**
  - boundaries always land after `\n`
  - a row spanning a buffer refill
  - a file with no trailing newline
  - an empty file
  - a header-only file
  - more threads than lines
- **CampaignStats and the merge:**
  - sums are correct
  - `Math.addExact` overflow is detected (seed values near `Long.MAX_VALUE`)
- **Metrics and Ranker:**
  - CTR and CPA HALF_UP rounding at the boundary (for example `0.00005` becomes `0.0001`)
  - zero conversions: CPA field is empty and the campaign is not in the CPA ranking
  - zero impressions: CTR field is empty and the campaign is not in the CTR ranking
  - tie-break by `campaign_id`
  - fewer than 10 campaigns
  - exact ranking where the rounded values tie but the exact values differ
- **CsvResultWriter:**
  - exact header
  - scale 2/4/2 formatting
  - no scientific notation for large totals
  - output directory is created
- **CliArgs:**
  - missing `--input`
  - input file missing (exit 1)
  - unknown flag (exit 2)
  - `--threads` validation

## Mandatory integration tests
- End to end on a generated CSV (about 1–5k rows, several campaigns, including malformed rows):
  - both output files match the expected content exactly (string compare)
  - the malformed-row count is correct
- **Parity:** `--threads 1` and `--threads 8` produce byte-identical outputs on the same input.
- Large-value test: totals beyond `Integer.MAX_VALUE` are still correct, which proves the `long` path works.

## Rules
- Write a failing test for every bug fix before the fix.
- Do not mock the file system. Use real temp files.
- `./mvnw test` must pass before any commit or benchmark.
