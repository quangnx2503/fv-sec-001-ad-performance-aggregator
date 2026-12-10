# AI Prompt Log (`PROMPTS.md`)

> All user prompts below are preserved **verbatim (as-is, unedited)** inside collapsible blocks for readability, accompanied by brief verification notes recording what was checked after each step.
> Workflow used: **Antigravity (AGY)** for architecture second-opinion & structured prompt design + **Claude Code** for repository setup, profiling, design, implementation, testing, and benchmarking.

## Workflow Overview

| Step | Prompt # | Tool | Goal | Status |
| :--- | :--- | :--- | :--- | :--- |
| Phase 0 — Planning | Prompt 1–2 | AGY | Read `doc/README.md`, plan Claude Code workflow & skill setup | Done |
| Phase 0 — Discovery | Prompt 3 | Claude Code (Plan) | Inspect repo, env (JDK/Maven/Docker), dataset peek, risks | Done |
| Phase 0 — Setup | Prompt 4 | Claude Code | Create `CLAUDE.md`, `.claude/rules/*`, `.claude/skills/*` | Done |
| Step 1 — Data Profile | Prompt 5 | Claude Code | `/clear` + `/profile-dataset` streaming scan on 1 GB CSV | Done |
| Step 1.5 — Roadmap Review | Prompt 6–7 | Claude Code + AGY | Review Steps 2–7 against rules, resolve conflicts, structure prompts | Done |
| Step 2 — Scaffold | Prompt 8 | Claude Code | `git init`, remote `origin`, `pom.xml`, jar-less `mvnw`, smoke test | Done |
| Step 3 — Detailed Design | Prompt 9 | Claude Code (Plan) | Class-level design & test mapping before coding | Done |
| Step 4 — Core Engine | Prompt 10 | Claude Code | Implement 6 core classes + JUnit 5 unit tests | Done |
| Step 5 — CLI & Ranking | Prompt 11 | Claude Code | Implement Metrics/Ranker/Writer/CLI + `*IT` tests + 1 GB run | Done |
| Step 6 — Verify & Benchmark | Prompt 12 | Claude Code | `/verify-outputs` + `/benchmark-1gb` (3 timed runs) on 1 GB CSV | Done |
| Step 7 — Docs, Docker & Audit | Prompt 13 | Claude Code | Root `README.md`, multi-stage `Dockerfile`, `/submission-audit` | Done |

---

## Phase 0 — Initial Planning & Claude Code Setup

### Prompt 1 — Project Kickoff & Step Planning (AGY)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Promt1:  AGY
First promt to Antiravity agent model neon high
Role:  SA, Senior Java
Context:  I have a project need to do. I want use Claude Code. 
Read file doc/README.md
Output:
Show for me hto start with this project and all stepp need to do. 
````

</details>

**Verified:**
- Reviewed and verified all steps to execute the challenge cleanly using Claude Code.

---

### Prompt 2 — Prepare Skill/Rule Setup Prompt (AGY)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Promt 2: AGY
 - Create promt send to claude code to get all skill rule need for this project
````

</details>

---

### Prompt 3 — Workspace Discovery & Risk Analysis (Claude Code — Plan Mode)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Promt 3: ClaudeCode use plan mode. It help caude code know and understand context of this task and source
    Role:
Solutions Architect & Senior Java Engineer.

Context:
I am starting a Java CLI project to solve the 1GB CSV Ad Performance Aggregator challenge in this workspace.
Before creating any code, rules, or skills, read `doc/README.md` and `.gitignore`, inspect the repository structure, check installed Java/Maven/Docker versions, and peek only at the first 5 lines and file size of `data/ad_data.csv` (do NOT load the full file into memory).
Do NOT create or modify any files yet.

Output format:
Provide a concise, structured report with these exact sections:
1. Requirements Summary (functional, CLI, output CSV formats, submission deliverables)
2. Technical Risks & Architecture Notes (1GB streaming/memory, CPU performance, numeric precision/overflow)
3. Open Decisions & Edge Cases (bullet list of ambiguities to confirm before coding, with your recommended default for each)
4. Environment & Workspace Status (JDK/Maven/Docker availability, gitignore/untracked file warnings)
````

</details>

---

### Prompt 4 — Create `CLAUDE.md`, Rules & Skills (Claude Code)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Promt 4: ClaudeCode get all skill and rule need for task

Role:
Principal Solutions Architect & Senior Java Engineer specializing in Claude Code project setup.

Context:
We just aligned on the requirements from `doc/README.md`, environment setup, and edge-case decisions for this Java 21 + Maven 1GB CSV Aggregator CLI project.
Now create the Claude Code project configuration so every next coding step follows strict performance, accuracy, testing, and submission standards:
- Root `CLAUDE.md` (concise, under 80 lines: architecture, Java 21 + Maven stack, build/run commands, core rules)
- `.claude/rules/`:
  - `java-performance.md` (scoped to `src/main/java/**`: streaming/chunked I/O, no `Files.readAllLines`, no per-row `String.split` or `BigDecimal`, `long` counters, thread-local merge, malformed-row handling)
  - `domain-metrics.md` (CTR/CPA formulas, zero-conversion/zero-impression handling, exact CSV headers & rounding, deterministic tie-breaking)
  - `testing-standards.md` (scoped to `src/test/**`: JUnit 5 unit + integration tests, mandatory edge cases & overflow tests)
  - `submission-guardrails.md` (never commit `data/ad_data.csv`, `*.zip`, or `doc/.idea/`; never edit or rewrite `PROMPTS.md`)
- `.claude/skills/<name>/SKILL.md` (with YAML `name` and `description` frontmatter):
  - `profile-dataset` (stream-inspect `data/ad_data.csv` stats safely)
  - `benchmark-1gb` (build shaded JAR, run 3 timed `-Xms128m -Xmx256m` runs, log time & peak memory to `benchmarks/`)
  - `verify-outputs` (validate `top10_ctr.csv` and `top10_cpa.csv` format, sorting, edge cases, and single-thread vs parallel parity)
  - `submission-audit` (run `mvn clean test package`, verify `git status` and all deliverables required by `doc/README.md`)

Output format:
1. Created File Tree (exact paths of all files created)
2. Brief Summary Table (File | Purpose | Scope/Trigger)
3. Next Action (tell me the exact first slash command/skill to run after `/clear`)
````

</details>

**Verified:**
- Verified all generated rules and skills and approved creation in `CLAUDE.md` and `.claude/`.

---

## Step 1 — Dataset Profiling (`/profile-dataset`)

### Prompt 5 — Reset Context & Stream-Profile 1 GB Dataset (Claude Code)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Promt 5: Claude Code
Clear and reset context to apply new skill, and CLAUDE.MD and rule 
/clear

After that promt:
/profile-dataset
To scan streaming file data to check row, quantity campain_id unique,.....
````

</details>

**Verified:**
- **File shape:** 1,043,304,870 bytes (~1.04 GB), 26,843,544 data rows (excluding header), CRLF (`\r\n`) with trailing `\r\n`.
- **Cardinality:** 50 distinct campaigns (`CMP001`–`CMP050`) → confirms in-memory `Map<String, CampaignStats>` uses negligible RAM (no DB needed).
- **Precision & overflow:** ~1.37e10 impressions/campaign (exceeds 32-bit `int` → `long` mandatory), spend `0.50`–`4976.81` (max 2 decimals → `long spendCents` exact and overflow-safe).
- **Ranking insight:** campaign totals are very close → Top 10 ranking must compare exact unrounded ratios, not rounded display values.
- **Data quality & testing gap:** 0 malformed rows, 326,361 zero-conversion rows, 0 zero-impression rows, 0 campaigns with total impressions/conversions = 0 → zero-impressions, zero-total-conversions, and malformed rows must be covered by synthetic unit tests.
- **Guardrail:** streamed in one awk pass (~4 min) without loading 1 GB into RAM; reference totals (`profile_totals.txt`, first line `#`) saved outside the repo for `/verify-outputs`.

---

## Step 1.5 — Roadmap Review & Prompt Structuring

### Prompt 6 — Review Steps 2–7 Against Rules (Claude Code — Plan Mode)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Promt6: Claude Code (Plan Mode, same session after /profile-dataset)

Context:
We finished Step 1 (`/profile-dataset`) on `data/ad_data.csv`. Key verified facts:
- 1,043,304,870 bytes (~1.04 GB), 26,843,544 data rows, CRLF (`\r\n`) with trailing `\r\n`, 0 malformed rows.
- 50 distinct campaigns (`CMP001`–`CMP050`) -> in-memory `Map<String, CampaignStats>` is tiny (no DB needed).
- Per-campaign totals: ~1.37e10 impressions (exceeds 32-bit `int` -> `long` mandatory), ~3.76e8 clicks, ~3.95e10 spend cents, ~2.04e7 conversions; spend range 0.50–4976.81 (max 2 decimals -> `long spendCents` is exact).
- Campaign CTR/CPA values are very close -> ranking MUST compare exact unrounded ratios, NOT rounded display values.
- Testing gap: real data has 0 malformed rows, 0 zero-impression campaigns, and 0 zero-total-conversion campaigns -> must test all of these with synthetic unit tests.
- Reference totals file for `/verify-outputs` is saved in temp scratchpad (`profile_totals.txt`, first line starts with `#`).

Remaining Roadmap (Steps 2 to 7):
- Step 2 — Maven + Java 21 Scaffold:
  Create `pom.xml` (Java 21, zero runtime deps, JUnit 5, `maven-shade-plugin` -> `target/ad-aggregator.jar`) and jar-less Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`). Verify `./mvnw -q test` passes with JDK 21.
- Step 3 — Detailed Design (Plan Mode):
  Design all classes under `com.adperformance.aggregator` (`Main`, `CliArgs`, `ChunkSplitter`, `RowParser`, `ChunkWorker`, `CampaignStats`, `ParseReport`, `Ranker`, `CsvResultWriter`), explicitly handling chunk newline boundaries, CRLF/LF, byte-level hot-path parsing, `long` + `Math.addExact`, exact unrounded CTR/CPA ranking + deterministic `campaign_id` tie-breaking, HALF_UP output formatting, malformed row skipping, and exit codes `0/1/2`.
- Step 4 — Core Engine + Unit Tests:
  Implement `CampaignStats`, `ParseReport`, `RowParser`, `ChunkSplitter`, `ChunkWorker` with JUnit 5 tests covering byte parsing, CRLF/LF, mid-line chunk splits, malformed rows, spend decimal variants, and `Math.addExact` overflow.
- Step 5 — CLI, Ranking, CSV Writer + Integration Tests:
  Implement `Ranker`, `CsvResultWriter`, `CliArgs`, `Main` with JUnit 5 tests closing the testing gap (zero impressions, zero total conversions, closely-spaced CTR/CPA that round identically, tie-breaking, <10 campaigns, header-only/empty/missing file, exit codes `0/1/2`, single-thread vs multi-thread parity). Verify `./mvnw -q clean test package`.
- Step 6 — Real 1 GB Verification & Benchmark:
  Run `/verify-outputs` (cross-check against `profile_totals.txt` and `--threads 1` parity) and `/benchmark-1gb` (3 timed runs with `-Xms128m -Xmx256m`, recording real time & peak memory to `benchmarks/*.txt` or `*.md`).
- Step 7 — Docs, Dockerfile & Submission Audit:
  Create root `README.md` (setup, run commands, libraries, real benchmark numbers, documented design decisions including no-DB choice, `long spendCents`, and exact unrounded ranking) and multi-stage `Dockerfile`. Run `/submission-audit` (do NOT edit `PROMPTS.md`).

Task for you right now (do NOT create or edit any files yet):
1. Review Steps 2–7 against `CLAUDE.md` and `.claude/rules/*` — point out any gaps, risks, or ordering improvements.
2. Break this into a concrete execution plan, and for each step suggest the exact concise prompt I should give you (including where I should `/clear` or switch Plan Mode on/off) so we execute cleanly step by step.
````

</details>

**Verified:**
- Approved Claude's gap analysis before writing any code: add `git init` in Step 2; use `FileChannel.read` + reused 4 MB heap `ByteBuffer` (avoid `MappedByteBuffer` RSS inflation on Windows); add `AggregationRunner` & `CampaignMetrics`; keep `clicks > impressions` and `conversions > clicks` as anomalies (not malformed); include stdout summary with `MemoryPoolMXBean` peak heap and exact stderr malformed summary; back up `profile_totals.txt` outside session scratchpad.

---

### Prompt 7 — Second-Opinion Review & Structured Prompt Generation (AGY)

- Used AGY to independently review Claude Code's Step 2–7 plan from Prompt 6 and verify there were no gaps or conflicting rules.
- Asked AGY to convert Steps 2–7 into structured `Role / Context / Task / Constraints / Output format` prompts and integrate the GitHub remote (`https://github.com/quangnx2503/fv-sec-001-ad-performance-aggregator.git`) into Step 2.

---

## Step 2 — Maven + Java 21 Scaffold & Git Init

### Prompt 8 — Scaffold Project & Verify Build (Claude Code — `/clear`, Plan Mode OFF)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Role:
Senior Java Build & DevOps Engineer.

Context:
We finished Step 1 (`/profile-dataset`) and aligned on the execution plan per `CLAUDE.md` and `.claude/rules/*`. The workspace is not initialized as a git repository yet, has no `pom.xml` or `src/`, and will be pushed later to `https://github.com/quangnx2503/fv-sec-001-ad-performance-aggregator.git`.

Task:
1. Initialize Git in the workspace root (`git init`), rename the default branch to `main` (`git branch -M main`), and add the remote `origin` pointing to `https://github.com/quangnx2503/fv-sec-001-ad-performance-aggregator.git`.
2. Create `pom.xml` configured for Java 21, `groupId` `com.adperformance`, `artifactId` `fv-sec-001-ad-performance-aggregator`, zero runtime dependencies, JUnit 5.11 (test scope), `maven-surefire-plugin` 3.5.x, and `maven-shade-plugin` producing `target/ad-aggregator.jar` with `Main-Class: com.adperformance.aggregator.Main`.
3. Add a jar-less Maven Wrapper (`only-script`, Maven 3.9.9: `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`) from the official `maven-wrapper-distribution`.
4. Add a minimal placeholder `Main` class under `com.adperformance.aggregator` and one JUnit 5 smoke test.
5. Verify `./mvnw -q test` and `./mvnw -q clean package` succeed using JDK 21 (`JAVA_HOME` per `CLAUDE.md`), and verify `git remote -v` and `git status --short`.

Constraints:
- Do NOT commit or push yet.
- Do NOT add any `.jar` file to the repo (jar-less wrapper only).
- Ensure `data/ad_data.csv`, `doc/.idea/`, and `target/` do NOT appear as untracked/staged files in `git status`.
- NEVER edit `PROMPTS.md` or modify `.gitignore` to un-ignore the dataset.

Output format:
1. Created File Tree
2. Verification Results (`./mvnw -q test`, `./mvnw -q clean package`, `git remote -v`, `git status --short`)
3. Any untracked-file warnings (e.g., `profile_totals.txt` if still inside the repo) and confirmation of readiness for Step 3
````

</details>

**Verified:**
- `git init`, branch `main`, and remote `origin` (`https://github.com/quangnx2503/fv-sec-001-ad-performance-aggregator.git`) configured cleanly.
- Created `pom.xml`, jar-less Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`), placeholder `Main`, and smoke test; `./mvnw -q test` & `./mvnw -q clean package` passed on JDK 21.
- `data/`, `.idea/`, and `target/` are properly ignored in `git status` (note: move `profile_totals.txt` outside repo before committing).

---

## Step 3 — Detailed Design (Plan Mode)

### Prompt 9 — Class-Level Design & Test Mapping (Claude Code — `/clear`, Plan Mode ON)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Role:
Principal Solutions Architect & Senior Java Performance Engineer.

Context:
Step 2 (Maven + Java 21 scaffold) is verified and builds cleanly. Before writing production code, we need a complete, unambiguous class-level design aligned with `CLAUDE.md`, all files in `.claude/rules/*`, `doc/README.md`, and the `/profile-dataset` findings (1.04 GB, 26.84M rows, CRLF with trailing `\r\n`, 50 campaigns, totals > `Integer.MAX_VALUE`, closely-spaced CTR/CPA ratios).

Task:
Design every class under `com.adperformance.aggregator` (`Main`, `CliArgs`, `ChunkSplitter`, `RowParser`, `ChunkWorker`, `CampaignStats`, `ParseReport`, `AggregationRunner`, `CampaignMetrics`, `Ranker`, `CsvResultWriter`) including responsibilities, key method signatures, and end-to-end data flow.
Explicitly settle:
- Newline-aligned parallel chunks read via reused 4 MB heap `ByteBuffer` with carry-over (`FileChannel.read`, no `MappedByteBuffer` to avoid Windows RSS inflation).
- CRLF/LF handling, trailing EOF `\r\n` not treated as a blank row, header skipped only in chunk 0 when exact.
- Byte-level hot-path parsing, whitespace trimming, campaign key caching, `long` counters + `long spendCents`, `Math.addExact` merge.
- Deterministic global malformed line numbers computed post-merge in `ParseReport`; anomalies (`clicks > impressions`, `conversions > clicks`) kept and counted (not malformed); invalid 10-char date treated as malformed.
- Exact unrounded cross-product CTR/CPA comparison + deterministic `campaign_id` ascending tie-break; `HALF_UP` formatting at output only.
- Stdout run summary (rows, malformed, elapsed ms, peak heap via `MemoryPoolMXBean`), stderr exact format `Skipped N malformed rows (first: ...)`, and exit codes `0/1/2`.
- Map every mandatory test case from `.claude/rules/testing-standards.md` to its target test class.

Constraints:
- Design ONLY — do NOT create or edit any source/test files in this turn.
- NEVER edit `PROMPTS.md`.

Output format:
1. Class & Responsibility Table (Class | Responsibility | Key Signatures)
2. Data Flow & Edge-Case Decisions
3. Mandatory Test Mapping (`testing-standards.md` requirement -> Test Class)
4. Saved Plan File Path (so I can reference it in Steps 4 and 5)
````

</details>

**Verified:**
- Approved the 11-class design (`Main`, `CliArgs`, `ChunkSplitter`, `RowParser`, `ChunkWorker`, `CampaignStats`, `ParseReport`, `AggregationRunner`, `CampaignMetrics`, `Ranker`, `CsvResultWriter`) with zero hot-path allocations.
- Confirmed key technical decisions: reused 4 MB heap `ByteBuffer` + carry-over (no `MappedByteBuffer`), byte-keyed FNV-1a campaign cache, UTF-8 BOM handling, `Math.addExact` overflow checks, 128-bit exact fraction comparison (`Math.multiplyHigh` + `Long.compareUnsigned`), post-merge global line numbers, and Surefire `*IT.java` inclusion in Step 5.
- Saved design plan file for Steps 4–5 reference; switched Plan Mode OFF before coding.

---

## Step 4 — Core Engine & Unit Tests

### Prompt 10 — Implement Core Engine + Unit Tests (Claude Code — `/clear`, Plan Mode OFF)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Role:
Senior Java Performance Engineer.

Context:
We approved the detailed design in `C:\Users\Admin\.claude\plans\pasted-content-id-3fd3-contex-silly-rose-of-4070c0f7-f367-41ad-9b08-a73bbbc28027.md`. Now we will implement the core streaming and parallel aggregation engine strictly following `CLAUDE.md`, `.claude/rules/java-performance.md`, and `.claude/rules/testing-standards.md`.

Task:
1. Implement `CampaignStats`, `ParseReport`, `RowParser`, `ChunkSplitter`, `ChunkWorker`, and `AggregationRunner` (with `Math.addExact` merge and post-merge global line number resolution).
2. Write comprehensive JUnit 5 unit tests covering all core requirements in `testing-standards.md` and the Step 3 test mapping: parser matrix, CRLF/LF, spend formats (`5`, `5.5`, `5.55`), rejections (`5.555`, `1e3`, negative, quoted, empty, wrong column count, bad date), whitespace trimming, exact header vs repeated header + UTF-8 BOM, buffer-refill spanning a row (tiny buffer e.g. 16 bytes), line longer than buffer, no trailing newline, empty & header-only files, more threads than lines, `Long.MAX_VALUE` overflow checks, and `ParseReport` global line number merge.
3. Run `./mvnw -q test` with JDK 21 and ensure all tests pass.

Constraints:
- Zero hot-path violations: no `readAllLines`, no `MappedByteBuffer`, no per-row `String.split`, regex, `BigDecimal`, or `Double.parseDouble`.
- No test may read `data/ad_data.csv`.
- Do NOT commit. NEVER edit `PROMPTS.md`.

Output format:
1. Implemented Source & Test Files Table
2. Test Execution Summary (`./mvnw -q test` pass count & runtime)
3. Edge Cases Verified Checklist
````

</details>

**Verified (Human-in-the-loop):**
- **Command & Result:** `./mvnw -q test` (JDK 21) passed **130/130 tests** (0 failures, 0 errors, 0 skipped) in ~1.5s test time (~9s full Maven run), covering 6 core production classes and 6 unit test suites.
- **Code & Guardrail Check:** Verified zero forbidden hot-path calls (`readAllLines`, `readAllBytes`, `MappedByteBuffer`, `String.split`, regex, `BigDecimal`, `parseDouble`, `Scanner`, `System.out`), zero tests touching `data/ad_data.csv`, and verified edge cases (tiny buffers 29–64 B, lines > buffer, BOM, CRLF/LF, `Long.MAX_VALUE` overflow, global malformed line numbers across 1/4/8/32 threads).
- **Design Adaptation & Gate Decision:** Approved per-worker `FileChannel` opening (instead of shared channel) to avoid Windows `needsPositionLock()` serialization bottleneck; core engine approved to proceed to Step 5.

---

## Step 5 — CLI, Metrics, Ranking, CSV Writer & Integration Tests

### Prompt 11 — Implement CLI, Ranking, Output Writer & Integration Tests (Claude Code — `/clear`, Plan Mode OFF)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Role:
Senior Java Software Engineer.

Context:
The core engine and 130 unit tests from Step 4 are green. Now complete the CLI, metrics, ranking, CSV output writer, and end-to-end integration tests per `C:\Users\Admin\.claude\plans\pasted-content-id-3fd3-contex-silly-rose-of-4070c0f7-f367-41ad-9b08-a73bbbc28027.md`, `.claude/rules/domain-metrics.md`, and `.claude/rules/testing-standards.md`.

Task:
1. Update `maven-surefire-plugin` in `pom.xml` (`<includes>` for `**/*Test.java` and `**/*IT.java`) so `./mvnw test` executes integration tests as well.
2. Implement `CampaignMetrics`, `Ranker`, `CsvResultWriter`, `CliArgs`, and `Main` (including stdout run summary with `MemoryPoolMXBean` peak heap, stderr malformed summary, and exit codes `0/1/2`).
3. Add JUnit 5 unit and `*IT` integration tests closing the profiling testing gap: zero impressions, zero total conversions, exact ranking where rounded display values tie, `campaign_id` tie-breaking, `<10` campaigns, `HALF_UP` rounding boundaries, no scientific notation, automatic output directory creation, `CliArgs` error cases, exit codes `0/1/2`, end-to-end generated ~2k-row CSV with malformed rows (exact string comparison), `--threads 1` vs `--threads 8` byte parity, and totals exceeding `Integer.MAX_VALUE`.
4. Run `./mvnw -q clean test package` and execute one real run on `data/ad_data.csv` with `-Xms128m -Xmx256m --input data/ad_data.csv --output results/`.

Constraints:
- No unit/integration test may read `data/ad_data.csv`.
- Do NOT commit. NEVER edit `PROMPTS.md`.

Output format:
1. Implemented Source & Test Files Table
2. Build & Test Summary (`./mvnw -q clean test package` pass count & runtime)
3. Real 1 GB Run Output Summary (exact stdout, stderr, and generated files in `results/`)
````

</details>

**Verified (Human-in-the-loop):**
- **Command & Result:** `./mvnw -q clean test package` (JDK 21) passed **215/215 tests** (130 Step 4 + 78 new unit + 7 `*IT` integration tests, 0 failures/errors) in ~1.8s test time (~11s full build) and produced `target/ad-aggregator.jar` (33.8 KB). Single cold run on 1.04 GB `data/ad_data.csv` (`-Xms128m -Xmx256m`) exited `0`: 26,843,544 rows, 50 campaigns, 0 malformed, **Peak heap: 45.0 MB**, 12.4 s wall time.
- **Code & Accuracy Check:** Confirmed all 20 output rows in `results/top10_ctr.csv` and `results/top10_cpa.csv` match Step 1 awk totals verbatim; all 10 CTR winners display `0.0275`, confirming exact 128-bit unrounded ratio comparison was critical for correct ranking. Verified `CampaignMetricsTest` (10,000 random 128-bit comparisons vs `BigInteger`) and `AggregatorIT` (hand-computed E2E CSVs, `--threads 1` vs `8` byte parity, totals > `Integer.MAX_VALUE`).
- **Gate Decision:** Approved Step 5; ready to run formal independent verification (`/verify-outputs`) and 3-run benchmark (`/benchmark-1gb`) in Step 6.

---

## Step 6 — Real 1 GB Verification & Benchmark

### Prompt 12 — Run `/verify-outputs` and `/benchmark-1gb` (Claude Code — `/clear`, Plan Mode OFF)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Role:
Performance & QA Verification Engineer.

Context:
The shaded JAR `target/ad-aggregator.jar` (33.8 KB) is built, all 215 unit/integration tests pass, and the initial 1 GB run succeeded (exit 0, Peak heap 45.0 MB). The reference ground-truth totals file from Step 1 is saved at `D:\fv-sec-001-software-engineer-challenge\profile_totals.txt` (note: first line starts with `#` and must be skipped).

Task:
1. Run `/verify-outputs` to validate `results/top10_ctr.csv` and `results/top10_cpa.csv` (exact format, headers, sorting, rounding, `--threads 1` vs parallel byte parity, and 100% independent cross-check against `D:\fv-sec-001-software-engineer-challenge\profile_totals.txt`).
2. Only if every verification check passes, run `/benchmark-1gb` (warm-up + 3 timed runs on `data/ad_data.csv` with `-Xms128m -Xmx256m`, recording real elapsed time, peak heap, and peak RSS into `benchmarks/*.txt`).
3. Ensure `results/top10_ctr.csv` and `results/top10_cpa.csv` are freshly generated from the final JAR.

Constraints:
- Never fabricate or estimate benchmark numbers.
- Do NOT commit yet. NEVER edit `PROMPTS.md`.

Output format:
1. Verification Checklist (Check | Status | Notes)
2. Benchmark Summary Table (Warm-up + Runs 1–3: Time, Peak Heap, Peak RSS + saved log file path)
3. Confirmation of readiness for Step 7
````

</details>

**Verified (Human-in-the-loop):**
- **Command & Result:** All **12/12 `/verify-outputs` checks PASS** (independent `BigInteger`/`BigDecimal` checker vs `profile_totals.txt`, exact top-10 re-ranking match, byte-identical `--threads 1` vs `--threads 8` parity). `/benchmark-1gb` on 1.04 GB `data/ad_data.csv` (i5-8300H 4C/8T, `-Xms128m -Xmx256m`, warm-up + 3 runs): **Median wall time 1,645 ms / app time 1,476 ms** (~707 MB/s, 3.38× speed-up over `--threads 1` at 4,993 ms), **Peak heap 46.0 MB**, **Peak RSS 119.8 MB** (single-thread: 8.0 MB heap / 61.2 MB RSS). Logged to `benchmarks/benchmark-2026-12-10.txt`.
- **Accuracy & Guardrail Check:** Confirmed exact 128-bit comparison decided both ordering and the 10th/11th cutoff (`CMP027` vs `CMP001` at `0.0275` CTR; `CMP024` vs `CMP023` at `19.33` CPA). Confirmed `results/top10_ctr.csv` and `results/top10_cpa.csv` were regenerated from the final JAR and verified byte-for-byte; `PROMPTS.md` untouched.
- **Gate Decision:** Approved Step 6; ready for Step 7 (root `README.md`, `Dockerfile`, and `/submission-audit`).

---

## Step 7 — Documentation, Dockerfile & Submission Audit

### Prompt 13 — Create Root `README.md`, `Dockerfile` & Run `/submission-audit` (Claude Code — `/clear`, Plan Mode OFF)

<details>
<summary>Raw Prompt (as-is)</summary>

````text
Role:
Technical Writer & Release Engineer.

Context:
Implementation (215/215 tests), `/verify-outputs` (12/12 PASS), and `/benchmark-1gb` all passed. Real benchmark metrics are recorded in `benchmarks/benchmark-2026-12-10.txt` (median 1,645 ms wall / 1,476 ms app time on 8 threads, 46.0 MB peak heap, 119.8 MB peak RSS on 1.04 GB input). We are preparing the final submission deliverables per `doc/README.md` and `.claude/rules/submission-guardrails.md`.

Task:
1. Create root `README.md` (do NOT modify `doc/README.md`) with these exact sections: `Setup`, `How to run`, `Libraries used`, `Processing time (1 GB)`, `Peak memory`, `Design decisions / edge cases` (explain no-DB choice for 50 campaigns, `long spendCents`, 128-bit exact unrounded CTR/CPA ranking including the 10th/11th tie boundary, 4 MB reused heap `ByteBuffer` without `mmap` to keep Windows RSS low, per-worker `FileChannel` to avoid Windows `needsPositionLock()` serialization, malformed vs anomaly policy), and `Tests`.
2. Create a clean multi-stage `Dockerfile` (`maven:3.9-eclipse-temurin-21` -> `eclipse-temurin:21-jre`), and truthfully note in `README.md` that it was not executed locally because Docker is not installed.
3. Run `/submission-audit` to verify clean build/tests, all deliverables, and `git status` guardrails.

Constraints:
- All performance numbers in `README.md` must match `benchmarks/benchmark-2026-12-10.txt` verbatim.
- Do NOT include personal local paths (`C:\Users\...`) in `README.md` or `Dockerfile`.
- NEVER edit `PROMPTS.md`.
- Do NOT commit or push without my explicit instruction.

Output format:
1. Created/Updated Files Summary
2. `/submission-audit` Full Report (Check | Status | Details)
3. Clean `git status` Summary & Remaining Manual Steps before Commit/Push
````

</details>

**Verified (Human-in-the-loop):**
- **Command & Result:** `/submission-audit` returned **PASS (0 failures)**: `./mvnw clean test package` passed **215/215 tests**, 33/33 output checks passed, fresh JAR run matches `results/top10_ctr.csv` and `results/top10_cpa.csv` byte-for-byte.
- **Deliverables & Guardrail Check:** Verified root `README.md` (all 7 required sections, numbers verbatim from `benchmarks/benchmark-2026-12-10.txt`, zero personal local paths), multi-stage `Dockerfile` + `.dockerignore` (preventing 1 GB `data/` upload into Docker build context), clean `git add .` dry run (45 files, max 28 KB, zero dataset/archive/`.idea`/`target`/JAR leaks), and `PROMPTS.md` untouched by Claude Code.
- **Final Gate Decision:** Approved for final commit (including `git update-index --chmod=+x mvnw` for Linux/macOS reviewers) and push to `https://github.com/quangnx2503/fv-sec-001-ad-performance-aggregator`.






