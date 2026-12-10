---
name: submission-audit
description: Pre-submission audit for the Ad Performance Aggregator. Runs mvnw clean test package, checks git status for forbidden or missing files, and confirms every deliverable required by doc/README.md (source, result CSVs, README sections, PROMPTS.md, optional Dockerfile and benchmarks). Use it before committing or pushing the final submission.
---

# Submission Audit

This skill is read-only apart from the build. It reports findings and does **not** commit, push, or edit `PROMPTS.md`.

## Steps
1. **Build gate.** Set the JDK as described in CLAUDE.md, then run `./mvnw clean test package`.
   - Record the test count and any failures or skips.
   - Any failure means the audit FAILS. Stop the deliverable checks there and report.
2. **Git state** (if `.git` does not exist, report that and skip to step 3):
   - `git status --porcelain` and `git ls-files`
   - FAIL if anything tracked or staged matches: `data/ad_data.csv`, `*.csv` outside `results/` and `src/test/resources/`,
     `*.zip`, `*.gz`, `doc/.idea/`, `.idea/`, `*.iml`, `target/`, `*.jar`, `*.hprof`.
   - FAIL if any tracked file is larger than 5 MB (`git ls-files -z | xargs -0 du -k | sort -n | tail`).
   - WARN if there are uncommitted changes to the deliverables, or untracked files that look like deliverables.
   - WARN if `git diff HEAD -- PROMPTS.md` shows changes. Only the user may change it, so just report the diff stat.
3. **Deliverables** (from `doc/README.md`):
   - [ ] Source under `src/main/java`, tests under `src/test/java`, `pom.xml`, and the `mvnw` wrapper scripts
   - [ ] `results/top10_ctr.csv` and `results/top10_cpa.csv` exist and are regenerated from the current build.
         Run the JAR to a temp directory and `cmp` the files. Also run a quick `/verify-outputs` format check.
   - [ ] Root `README.md` has these sections: Setup, How to run, Libraries used, Processing time (1 GB),
         Peak memory, Design decisions / edge cases, Tests
   - [ ] The README performance numbers match a file in `benchmarks/`
   - [ ] `PROMPTS.md` exists at the repo root and is not empty
   - [ ] Optional: `Dockerfile` (static review only, because Docker is not installed) and `benchmarks/*.txt|*.md`
4. **Code-quality scan:**
   - grep `src/main` for `TODO`, `FIXME`, `printStackTrace`, commented-out code blocks, `System.out.println`
     outside the CLI summary, `readAllLines`, `String.split`, and `parseDouble`.
   - Confirm `.gitignore` still ignores `ad_data.csv`, `*.zip` and `.idea/`.
5. **Report:** a PASS/WARN/FAIL table per item and an overall verdict. Then list the exact commands the user
   should run to commit and push. Do not run them.
