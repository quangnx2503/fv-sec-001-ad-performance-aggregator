# Ad Performance Aggregator — Java 21 CLI

Reads the ~1 GB `data/ad_data.csv` (about 26M rows, CRLF line endings, columns
`campaign_id,date,impressions,clicks,spend,conversions`) in a single pass and writes
`top10_ctr.csv` and `top10_cpa.csv`. The challenge brief is in `doc/README.md`; treat it as the spec.

## Stack
- Java 21 (records, sealed types and virtual threads allowed) with Maven, built through the Maven Wrapper (`mvnw`).
- No runtime dependencies. JUnit 5 for tests. maven-shade-plugin builds the runnable JAR.
- Base package: `com.adperformance.aggregator`.

## Architecture (single pass, chunked, parallel)
```
Main/CliArgs -> ChunkSplitter (FileChannel, newline-aligned chunks, one per core)
             -> ChunkWorker xN (byte-level RowParser -> thread-local Map<String, CampaignStats>)
             -> merge -> Ranker (top-10 CTR desc, top-10 CPA asc) -> CsvResultWriter
```
- `CampaignStats` holds `long` impressions, clicks, spendCents and conversions. It never holds a double.
- `ParseReport` counts the malformed rows skipped and keeps the first N line numbers.
- Computing metrics and formatting with `BigDecimal` happens **only** at output time, for about 50 rows.

## Environment (Windows, Git Bash or PowerShell)
The JDK is not on PATH. Set it per shell before any build:
- Bash: `export JAVA_HOME="/c/Users/Admin/.jdks/openjdk-21.0.2"; export PATH="$JAVA_HOME/bin:$PATH"`
- PowerShell: `$env:JAVA_HOME="C:\Users\Admin\.jdks\openjdk-21.0.2"; $env:Path="$env:JAVA_HOME\bin;$env:Path"`
Maven is not installed, so always use `./mvnw` (`mvnw.cmd` in PowerShell). Docker is not installed.

## Commands
- Test: `./mvnw -q test`
- Build: `./mvnw -q clean package` produces `target/ad-aggregator.jar`
- Run: `java -Xms128m -Xmx256m -jar target/ad-aggregator.jar --input data/ad_data.csv --output results/`
- Single-threaded parity run: add `--threads 1`
- Exit codes: 0 means OK, 1 means an I/O or processing error, 2 means a usage error.

## Core rules
1. Never load the whole file into memory. Do not use `readAllLines`, `Files.lines()...collect`, or `readAllBytes` on the input.
2. Hot path: no `String.split`, regex, `BigDecimal`, `Double.parseDouble` or boxing per row.
3. All totals are `long`. Spend is stored as integer cents. Use `Math.addExact` in the merge step.
4. Output must be deterministic: break ties by `campaign_id` ascending, round HALF_UP, use exact headers.
   See `.claude/rules/domain-metrics.md`.
5. A malformed row is skipped and counted, never fatal. A missing file or bad arguments gives a clear stderr message and a non-zero exit code.
6. Every behaviour change comes with tests. See `.claude/rules/testing-standards.md`.
7. Clean code: meaningful names, no dead or commented-out code, no `System.out` debugging left behind.
8. Submission safety: see `.claude/rules/submission-guardrails.md`. Never touch `PROMPTS.md`.

## Rules and skills
- Rules live in `.claude/rules/`: `java-performance`, `domain-metrics`, `testing-standards`, `submission-guardrails`.
- Skills: `/profile-dataset`, `/benchmark-1gb`, `/verify-outputs`, `/submission-audit`.

## Deliverables (from doc/README.md)
- Source code.
- `results/top10_ctr.csv` and `results/top10_cpa.csv`, both committed.
- `README.md` at the repo root, covering setup, how to run, libraries, time for the 1 GB file, peak memory, and the design decisions.
- `PROMPTS.md`, raw and as the user typed it.
- Optional: `Dockerfile` and benchmark logs in `benchmarks/` (`.txt` or `.md` files, because `*.log` is gitignored).
