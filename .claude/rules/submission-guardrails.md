# Submission Guardrails

## Never commit
- `data/ad_data.csv` (about 1 GB) or any other copy of the dataset, in any location.
- `*.zip`, `*.gz`, or other archives.
- `doc/.idea/` or any other IDE metadata (`.idea/`, `*.iml`, `.vscode/`).
- `target/`, built JARs, `hs_err_pid*`, or heap dumps (`*.hprof`).
- Secrets, local absolute paths in docs (apart from the documented JDK setup note), or personal data.

Before every commit, run `git status --porcelain` and `git diff --cached --stat`. Abort if any of the
paths above is staged, or if any staged file is larger than 5 MB.

## Must commit
- Source, `pom.xml`, the Maven Wrapper scripts (`mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`).
- `results/top10_ctr.csv` and `results/top10_cpa.csv`, regenerated from the final build.
- `README.md` at the repo root, `PROMPTS.md`, `Dockerfile` (optional), and `benchmarks/*.txt|*.md` (optional).

## PROMPTS.md is user-owned
- **Never** edit, rewrite, reformat, spell-check, reorder or "clean up" `PROMPTS.md`, even if asked
  indirectly as part of a broader task. The brief requires the prompts raw and unedited.
- Only the user adds to it. If it seems to be missing something, tell the user. Do not change the file.

## Git hygiene
- Do not commit or push unless the user asks. Use clear commit messages.
- Do not change `.gitignore` to un-ignore the dataset or the archives.
- `*.jar` is ignored. Use the jar-less Maven Wrapper (`-Dtype=only-script`) so nothing needs an exception.
- `*.log` is ignored. Write benchmark logs as `.txt` or `.md`.

## Docs and README must be truthful
- Processing time and peak memory in `README.md` must come from real `/benchmark-1gb` runs that are recorded in
  `benchmarks/`. Never invent or estimate numbers without labelling them as estimates.
