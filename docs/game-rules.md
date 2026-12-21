# Game rules

## Board and arrows
* Square board, 8×8 to 12×12 in the campaign (5×5 tutorial, 9–11 for daily challenges).
* Every arrow is straight, 2–6 cells long, and points UP, DOWN, LEFT or RIGHT.
* In level JSON, `row`/`col` is the arrow **head**. The body extends `length − 1` cells behind the head.
* Arrows never overlap.

## Moves
* Tapping an arrow slides it toward its head. It **escapes** (leaves the board) only if every cell between its head and the edge is empty.
* If any cell on that path is occupied, the arrow bumps back, nothing moves and it counts as a **mistake**.
* Three mistakes end the level (**failed**). From the failure screen you can undo the losing tap, take a hint, retry or go back to the level map.
* Clearing every arrow wins the level.

## Scoring
| Mistakes | Stars |
| --- | --- |
| 0 | ★★★ |
| 1 | ★★ |
| 2 | ★ |

Coins: first clear pays `10 + 5 × stars`. A replay only pays `5 ×` the stars you improved by, so rewards are never granted twice. Daily challenge pays `50 + 10 × (streak − 1)` coins (capped at day 7), once per day.

## Why every published level is solvable
Removing an arrow only ever empties cells, so it can never block another arrow. That makes the game *monotone*: a board is solvable exactly when repeatedly removing any free arrow clears it, and the order of free moves never matters. Players can still lose by tapping blocked arrows, which is where the challenge comes from.

## Generator (generator version 1)
1. Start with an empty board.
2. **Reverse construction**: repeatedly pick a random placement whose cells are free and whose escape path does not cross any arrow already placed. The reversed insertion order is a valid removal order. Placements that sit on existing escape paths are weighted up, so later levels are more tangled.
3. **Densify** (medium and harder): try extra arrows in the gaps; keep one only if the board stays solvable. This gives 85–93% fill on hard and expert boards.
4. Renumber arrows in reading order so ids do not reveal the solution.
5. Run the independent DFS solver and replay its solution. Any failure rejects the board and the generator retries with a derived seed, up to a retry and time budget.
6. Save the puzzle with its seed and generator version so it can be regenerated bit for bit.

Campaign layout (`Campaign.kt`):

| Levels | Difficulty | Board | Arrow length |
| --- | --- | --- | --- |
| 1–100 | Beginner | 8×8 | 2–3 |
| 101–300 | Easy | 9×9 | 2–4 |
| 301–550 | Medium | 10×10 | 2–4 |
| 551–800 | Hard | 11×11 | 2–5 |
| 801–1000 | Expert | 12×12 | 2–6 |

## Solver and verifier
* `PuzzleSolver`: depth-first search with backtracking, a memo of dead-end states and a node budget so a bad board can never hang CI or a phone.
* `PuzzleVerifier.problems/isStructurallyValid`: board size, arrow length, ids, bounds and overlap.
* `PuzzleVerifier.replay`: replays a removal order with the real game rules.
* `scripts/validate_levels.py`: a second, independent implementation in Python used in CI.
