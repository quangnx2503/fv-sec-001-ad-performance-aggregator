---
name: benchmark-1gb
description: Build the shaded JAR and benchmark the aggregator on the real 1 GB data/ad_data.csv. Runs 3 timed runs with -Xms128m -Xmx256m, records wall time, peak RSS (working set) and peak heap, and writes a log to benchmarks/. Use it before updating README performance numbers.
---

# Benchmark 1 GB

## Preconditions
- Set the JDK first (see CLAUDE.md, Environment).
- `./mvnw -q test` passes. If it does not, stop and report.
- `data/ad_data.csv` exists. Record its size.

## Steps
1. Build: `./mvnw -q clean package -DskipTests` and confirm `target/ad-aggregator.jar` exists.
2. Collect environment info for the log:
   - `java -version`
   - CPU model and core count (PowerShell `Get-CimInstance Win32_Processor | Select Name,NumberOfLogicalProcessors`)
   - total RAM
   - OS
   - input size in bytes
3. Do one untimed warm-up run, so the OS file cache is warm. Then do **3 timed runs**. Peak RSS is sampled by polling,
   because there is no `/usr/bin/time` on Windows. Use PowerShell:
   ```powershell
   $env:JAVA_HOME="C:\Users\Admin\.jdks\openjdk-21.0.2"
   $java = "$env:JAVA_HOME\bin\java.exe"
   $args = '-Xms128m','-Xmx256m','-jar','target/ad-aggregator.jar','--input','data/ad_data.csv','--output','results/'
   1..3 | ForEach-Object {
     $sw = [Diagnostics.Stopwatch]::StartNew()
     $p = Start-Process $java -ArgumentList $args -NoNewWindow -PassThru -RedirectStandardOutput "$env:TEMP\bench_out_$_.txt"
     $peak = 0
     while (-not $p.HasExited) { $p.Refresh(); if ($p.PeakWorkingSet64 -gt $peak) { $peak = $p.PeakWorkingSet64 }; Start-Sleep -Milliseconds 50 }
     $sw.Stop()
     "run=$_ exit=$($p.ExitCode) wall_ms=$($sw.ElapsedMilliseconds) peak_rss_mb=$([math]::Round($peak/1MB,1))"
     Get-Content "$env:TEMP\bench_out_$_.txt"
   }
   ```
   The app's stdout summary should include its own elapsed time, the row count, and its peak heap (from
   `MemoryPoolMXBean.getPeakUsage`). Record those too.
4. Any non-zero exit fails the benchmark. Report it and do not write numbers into the README.
5. Write `benchmarks/benchmark-YYYY-MM-DD.txt` (not `.log`, which is gitignored). It contains:
   - the environment block
   - the exact command
   - the 3 runs (wall ms, app ms, peak RSS MB, peak heap MB, rows, malformed)
   - min, median and max
   - the git commit hash, if one exists
6. Optionally run once more with `--threads 1` and record it, to show the parallel speed-up.
7. Print a summary table: median time, peak RSS and peak heap. Offer to update the README performance section
   with these **measured** numbers only.

## Notes
- Do not close other applications or change system settings. Mention any background load you notice.
- Delete the temporary stdout files afterwards. Results in `results/` are overwritten with the same content.
