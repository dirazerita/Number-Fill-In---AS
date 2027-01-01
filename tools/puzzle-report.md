# Puzzle report

Made by `:tools:generatePuzzles --count 240 --seed 2027`. 4800 puzzles, 339236 bytes.
Each puzzle was solved by the exact solver and has exactly one solution.

- Compared at once: how many open numbers of two crossing slots a person has to compare in the hardest step. 0 means never.
- Comparisons: crossings that ruled numbers out. Look-ahead: trials that ended in a dead end.
- Ranges are lowest, median and highest.

| Size | Level | Puzzles | Numbers | Compared at once | Comparisons | Look-aheads | Score | With starters | Two-digit slots |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 9x9 | Easy | 240 | 28 / 30 / 36 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 28 / 44 / 57 | 3 | 14% at most |
| 9x9 | Medium | 240 | 26 / 30 / 36 | 4 / 6 / 6 | 1 / 7 / 27 | 0 / 0 / 0 | 56 / 90 / 159 | 1 | 14% at most |
| 9x9 | Hard | 240 | 28 / 32 / 36 | 8 / 8 / 12 | 4 / 18 / 52 | 0 / 0 / 0 | 104 / 140 / 260 | 0 | 14% at most |
| 9x9 | Expert | 240 | 30 / 34 / 36 | 16 / 16 / 24 | 4 / 26 / 65 | 0 / 0 / 0 | 147 / 208 / 349 | 0 | 12% at most |
| 11x11 | Easy | 240 | 40 / 46 / 52 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 47 / 66 / 80 | 3 | 15% at most |
| 11x11 | Medium | 240 | 38 / 46 / 54 | 4 / 6 / 6 | 1 / 6 / 19 | 0 / 0 / 0 | 72 / 107 / 147 | 1 | 15% at most |
| 11x11 | Hard | 240 | 40 / 48 / 56 | 8 / 8 / 12 | 2 / 17 / 65 | 0 / 0 / 0 | 107 / 161 / 326 | 0 | 15% at most |
| 11x11 | Expert | 240 | 44 / 48 / 54 | 16 / 16 / 24 | 7 / 55 / 117 | 0 / 0 / 0 | 177 / 317 / 542 | 0 | 14% at most |
| 13x13 | Easy | 240 | 56 / 62 / 72 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 71 / 91 / 114 | 4 | 14% at most |
| 13x13 | Medium | 240 | 54 / 64 / 74 | 4 / 6 / 6 | 1 / 6 / 26 | 0 / 0 / 0 | 97 / 136 / 198 | 2 | 14% at most |
| 13x13 | Hard | 240 | 56 / 64 / 74 | 8 / 8 / 12 | 3 / 17 / 67 | 0 / 0 / 0 | 133 / 187 / 350 | 0 | 14% at most |
| 13x13 | Expert | 240 | 56 / 66 / 72 | 16 / 16 / 32 | 5 / 48 / 139 | 0 / 0 / 0 | 199 / 324 / 645 | 0 | 14% at most |
| 15x15 | Easy | 240 | 74 / 84 / 94 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 93 / 125 / 152 | 11 | 15% at most |
| 15x15 | Medium | 240 | 74 / 84 / 94 | 4 / 6 / 6 | 1 / 5 / 25 | 0 / 0 / 0 | 129 / 165 / 234 | 1 | 15% at most |
| 15x15 | Hard | 240 | 72 / 84 / 94 | 8 / 12 / 12 | 3 / 13 / 70 | 0 / 0 / 0 | 161 / 216 / 403 | 1 | 15% at most |
| 15x15 | Expert | 240 | 70 / 84 / 98 | 16 / 16 / 128 | 9 / 45 / 253 | 0 / 0 / 0 | 234 / 346 / 1543 | 0 | 15% at most |
| 17x17 | Easy | 240 | 98 / 108 / 114 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 131 / 161 / 185 | 24 | 14% at most |
| 17x17 | Medium | 240 | 96 / 108 / 118 | 4 / 6 / 6 | 1 / 6 / 42 | 0 / 0 / 0 | 169 / 209 / 305 | 3 | 14% at most |
| 17x17 | Hard | 240 | 96 / 108 / 120 | 8 / 12 / 12 | 3 / 16 / 71 | 0 / 0 / 0 | 189 / 260 / 425 | 2 | 15% at most |
| 17x17 | Expert | 240 | 96 / 108 / 120 | 8 / 16 / 32 | 6 / 45 / 210 | 0 / 0 / 1 | 272 / 377 / 967 | 3 | 15% at most |

| Level | Puzzles | Compared at once | Comparisons | Needs look-ahead | Hardest step |
| --- | --- | --- | --- | --- | --- |
| Easy | 1200 | 0 / 0 / 0 | 0 / 0 / 0 | 0 | digit match (1200) |
| Medium | 1200 | 4 / 6 / 6 | 1 / 6 / 42 | 0 | elimination (1200) |
| Hard | 1200 | 8 / 8 / 12 | 2 / 16 / 71 | 0 | elimination (1200) |
| Expert | 1200 | 8 / 16 / 128 | 4 / 45 / 253 | 1 | elimination (1199), look ahead (1) |
