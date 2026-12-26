# CORE-D-113 · Full run compared with the pilot

At 200 concepts, the two patches reduced the median parse time from **11.754 s to 1.487 s (7.90×)**. The median for P2PP alone was 10.341 s. Enabling the index in Core therefore gave a further 6.95× over P2PP alone. Each speedup divides medians from the same run.

| Concepts | Lines | Pilot base / both (s) | Pilot gain | Full base (s) | Full P2PP only (s) | Full both (s) | Full gain |
|---:|---:|---:|---:|---:|---:|---:|---:|
|25|1159|0.487 / 0.255|1.91×|0.291|0.254|0.148|1.97×|
|50|2309|1.670 / 0.583|2.87×|0.852|0.739|0.336|2.54×|
|100|4609|6.855 / 1.352|5.07×|2.391|2.222|0.699|3.42×|
|200|9209|67.987 / 3.103|21.91×|11.754|10.341|1.487|7.90×|

The pilot ran on a virtualized AMD EPYC 9V74. After an environment restart, all measurements from the interrupted attempt were excluded. All nine retained JVMs ran on an AMD EPYC 9V45. The observed execution order was P2PP 0, both 0, P2PP 1, both 1, base 1, both 2, base 2, P2PP 2, base 0. The repeated baseline fork ran last. The original issue used Apple silicon. The synthetic sources reproduce the described structure and line counts, with nine properties and five four-statement behaviours per concept. The original source generator was unavailable.

The pilot used one JVM per variant with one warm-up round and three measured rounds. The full run used three separate JVMs per variant with two warm-up rounds and five measured rounds each. Every round covered all four sizes. We pooled 15 measured calls per cell, excluding all 72 warm-up calls. At 200 concepts the individual JVM medians ranged from 11.28 to 11.84 s for baseline and 1.41 to 1.51 s for both patches. The 21.91× pilot gain did not repeat. Relative to the pilot, the baseline fell by 82.7% and the patched time by 52.1%. Hardware, scheduling, warm-up and sample size can all affect this comparison.

The log-log slopes over four sizes were 1.71 for the original issue, 2.34 / 2.31 / 1.20 for the pilot and 1.75 / 1.76 / 1.10 for the full run (base / P2PP only / both). With both patches the full-run doubling factors were 2.27, 2.08 and 2.13. These empirical slopes do not establish an asymptotic complexity bound. The timer covers the full parse with finalization, without phase-level profiling.

[Comparison](comparison/comparison.csv) · [Per-JVM medians](comparison/forks.csv) · [Dispersion](comparison/timings.csv) · [Scaling fits](comparison/scaling.csv) · [Reproduction](README.md)
