---
name: profile-dataset
description: Inspect data/ad_data.csv (~1 GB) safely by streaming it, without loading it into memory. Reports file size, row count, distinct campaigns, per-campaign totals, malformed or edge-case rows, and value ranges. Use it to build expected values for tests or to cross-check the aggregator output.
---

# Profile Dataset

Inspect `data/ad_data.csv` without loading it into memory. The output is a reference for tests and for `/verify-outputs`.

## Safety rules
- **Never** use the Read tool on the full file or `cat` it. Only use `head`, `tail -c`, `wc`, `awk` and `od`, which all stream.
- Never copy the dataset anywhere inside the repo.
- Print only summaries. Never dump rows beyond the first or last 5.

## Steps (Git Bash)
1. Size and shape:
   ```bash
   ls -l data/ad_data.csv
   head -n 5 data/ad_data.csv
   tail -c 200 data/ad_data.csv | od -c | tail -4   # line endings and trailing newline
   ```
2. One streaming awk pass, which takes about 30–90 s. It strips `\r` and checks field shape:
   ```bash
   awk -F',' '
     { sub(/\r$/, "") }
     NR==1 { next }
     NF!=6 || $3!~/^[0-9]+$/ || $4!~/^[0-9]+$/ || $6!~/^[0-9]+$/ || $5!~/^[0-9]+(\.[0-9]{1,2})?$/ \
       { bad++; if (bad<=5) print "MALFORMED line " NR ": " $0 > "/dev/stderr"; next }
     { rows++; imp[$1]+=$3; clk[$1]+=$4; conv[$1]+=$6
       split($5, p, "."); f=p[2]; while (length(f)<2) f=f "0"; cents[$1]+=p[1]*100+f
       if ($4>$3) clkGtImp++; if ($6==0) zeroConvRows++; if ($3==0) zeroImpRows++
       if (min5==""||$5+0<min5) min5=$5+0; if ($5+0>max5) max5=$5+0 }
     END {
       printf "rows=%d malformed=%d campaigns=%d clicks>imps=%d zeroConvRows=%d zeroImpRows=%d spend[min=%s max=%s]\n",
         rows, bad, length(imp), clkGtImp, zeroConvRows, zeroImpRows, min5, max5
       for (c in imp) printf "%s,%d,%d,%d.%02d,%d\n", c, imp[c], clk[c], int(cents[c]/100), cents[c]%100, conv[c]
     }' data/ad_data.csv | sort > "$TMPDIR/profile_totals.txt"
   head -1 "$TMPDIR/profile_totals.txt"; wc -l "$TMPDIR/profile_totals.txt"
   ```
   Note: awk numbers are doubles, which are exact up to 2^53. Totals of about 1e12 cents stay well within that.
3. Report:
   - size in bytes
   - row count
   - malformed count
   - distinct campaigns
   - spend range
   - edge-case counts (zero conversions, zero impressions, clicks > impressions)
   - whether any campaign has **total** conversions = 0 or **total** impressions = 0
   - the path of the per-campaign totals file
4. Store the totals file only in the scratchpad or `$TMPDIR`, never in the repo.

## Output
A short table of the stats, plus the absolute path to the per-campaign totals
(`campaign_id,impressions,clicks,spend,conversions`) for use by `/verify-outputs`.
