---
paths:
  - "src/main/java/**"
---

# Java Performance Rules (production code)

The input is about 1 GB and about 26M rows. Every per-row allocation or conversion is multiplied by 26M.

## I/O
- Read the input in chunks. Split the file with `FileChannel` into N byte ranges, where N defaults to
  `Runtime.availableProcessors()` and can be overridden with `--threads`. Align each boundary to the next `\n`.
- A worker reads its range through a reused direct or heap `ByteBuffer` (1–8 MB), or a `MappedByteBuffer`
  for ranges under 2 GB. Rows that span two buffer refills must be carried over correctly.
- **Forbidden on the input:** `Files.readAllLines`, `Files.readAllBytes`, `Files.lines(...).collect`,
  `Scanner`, and anything else that keeps the whole file or every line.
- Skip the header only in the chunk that starts at offset 0.
- Treat `\r\n` and `\n` the same. Strip a trailing `\r`.

## Parsing (hot path)
- Parse bytes by hand: one scan per line, finding the commas by position.
- **Forbidden per row:** `String.split`, regex, `Double.parseDouble`, `new BigDecimal`, `Integer.valueOf`
  (boxing), streams and lambdas that allocate, and string concatenation.
- Parse integers digit by digit into a `long`. Reject an empty field, a sign, or a non-digit.
- Parse spend as fixed point into **long cents**: digits, an optional `.`, then 0–2 fraction digits. Anything
  else is malformed: more than 2 fraction digits, an exponent, or a sign.
- Campaign key: build a `String` only when it is not cached. For example, look it up by a hash of the
  bytes in a small per-worker map, or intern the key bytes with a reused lookup buffer.

## Aggregation
- `CampaignStats` is a mutable final class with `long` fields: impressions, clicks, spendCents and conversions.
- Each worker owns its own `HashMap<String, CampaignStats>`. There is no shared mutable state and no
  locks or atomics in the hot loop.
- Merge the worker maps after `join`, using `Math.addExact`. An overflow fails loudly; it never wraps.
- Use a fixed platform thread pool or virtual threads, and always shut them down (try-with-resources executor).

## Malformed rows
- A malformed row means: wrong field count, an empty or non-numeric number, a negative value,
  `clicks > impressions` (count it but keep the row; see domain rules), a blank line, a repeated header line,
  or a quoted field.
- The row is skipped and counted in a per-worker `ParseReport` (count plus the first 10 line numbers or offsets),
  and the reports are merged at the end.
- Never throw out of the hot loop for bad data. Throw only for I/O failures.
- Print one summary line to stderr at the end: `Skipped N malformed rows (first: ...)`.

## General
- Use `BigDecimal` and `String.format` only in the output stage, for at most about 50 campaigns.
- No logging frameworks. Use stderr for diagnostics and stdout for the final run summary (rows, time, files).
- Keep classes small and single-purpose. Do not optimise prematurely outside the parse loop; profile first.
