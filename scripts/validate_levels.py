#!/usr/bin/env python3
"""Independent level-catalogue validator (no shared code with the Kotlin engine).

Checks every level listed in manifest.json:
  * manifest/file consistency, duplicate ids, gaps, orphan files
  * board size 8..12, arrow length 2..6, coordinates inside the board, no overlaps
  * solvable: repeatedly removes any arrow whose path to the edge is empty.
    Removing an arrow never blocks another, so this greedy closure decides solvability
    exactly; the removal order found is then replayed from scratch.

Usage: python3 scripts/validate_levels.py [levels_dir] [--min-levels 1000]
Exit code 0 when every check passes.
"""
import argparse
import json
import os
import sys

DIRS = {"UP": (-1, 0), "DOWN": (1, 0), "LEFT": (0, -1), "RIGHT": (0, 1)}
DIFFICULTY_ORDER = ["beginner", "easy", "medium", "hard", "expert"]


def cells(a):
    dr, dc = DIRS[a["direction"]]
    return [(a["row"] - dr * k, a["col"] - dc * k) for k in range(a["length"])]


def path(a, n):
    dr, dc = DIRS[a["direction"]]
    r, c = a["row"] + dr, a["col"] + dc
    while 0 <= r < n and 0 <= c < n:
        yield (r, c)
        r, c = r + dr, c + dc


def structural_problems(p):
    out = []
    n = p.get("boardSize")
    if not isinstance(n, int) or not 8 <= n <= 12:
        return [f"board size {n!r} outside 8..12"]
    arrows = p.get("arrows") or []
    if not arrows:
        out.append("no arrows")
    ids = [a["id"] for a in arrows]
    if len(ids) != len(set(ids)):
        out.append("duplicate arrow ids")
    seen = {}
    for a in arrows:
        if a.get("direction") not in DIRS:
            out.append(f"arrow {a['id']} bad direction {a.get('direction')!r}")
            continue
        if not 2 <= a["length"] <= 6:
            out.append(f"arrow {a['id']} length {a['length']}")
        for cell in cells(a):
            if not (0 <= cell[0] < n and 0 <= cell[1] < n):
                out.append(f"arrow {a['id']} cell {cell} outside board")
            elif cell in seen:
                out.append(f"arrow {a['id']} overlaps arrow {seen[cell]} at {cell}")
            else:
                seen[cell] = a["id"]
    return out


def solve(p):
    n = p["boardSize"]
    grid = {}
    for a in p["arrows"]:
        for cell in cells(a):
            grid[cell] = a["id"]
    remaining = {a["id"]: a for a in p["arrows"]}
    order = []
    progress = True
    while remaining and progress:
        progress = False
        for aid in sorted(remaining):
            a = remaining[aid]
            if all(c not in grid for c in path(a, n)):
                for cell in cells(a):
                    del grid[cell]
                del remaining[aid]
                order.append(aid)
                progress = True
                break
    return order if not remaining else None


def replay(p, order):
    n = p["boardSize"]
    grid = {}
    for a in p["arrows"]:
        for cell in cells(a):
            grid[cell] = a["id"]
    byid = {a["id"]: a for a in p["arrows"]}
    if sorted(order) != sorted(byid):
        return False
    for aid in order:
        a = byid[aid]
        if any(c in grid for c in path(a, n)):
            return False
        for cell in cells(a):
            del grid[cell]
    return not grid


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("levels_dir", nargs="?", default="app/src/main/assets/levels")
    ap.add_argument("--min-levels", type=int, default=1000)
    args = ap.parse_args()

    errors = []
    with open(os.path.join(args.levels_dir, "manifest.json"), encoding="utf-8") as f:
        manifest = json.load(f)
    entries = manifest["levels"]
    ids = [e["id"] for e in entries]
    if len(entries) < args.min_levels:
        errors.append(f"only {len(entries)} levels, need {args.min_levels}")
    if manifest.get("totalLevels") != len(entries):
        errors.append("totalLevels does not match number of entries")
    if len(ids) != len(set(ids)):
        errors.append("duplicate level ids in manifest")
    if ids != list(range(1, len(ids) + 1)):
        errors.append("level ids are not 1..N in order")

    listed = set()
    prev = None
    stats = {"solved": 0, "arrows": 0}
    for e in entries:
        fp = os.path.join(args.levels_dir, e["file"])
        listed.add(os.path.normpath(fp))
        if not os.path.isfile(fp):
            errors.append(f"level {e['id']}: missing file {e['file']}")
            continue
        with open(fp, encoding="utf-8") as f:
            p = json.load(f)
        if p.get("id") != e["id"]:
            errors.append(f"level {e['id']}: file contains id {p.get('id')}")
        probs = structural_problems(p)
        if probs:
            errors.append(f"level {e['id']}: {'; '.join(probs[:3])}")
            continue
        order = solve(p)
        if order is None:
            errors.append(f"level {e['id']}: unsolvable")
            continue
        if not replay(p, order):
            errors.append(f"level {e['id']}: solution replay failed")
            continue
        if prev is not None:
            if p["boardSize"] < prev["boardSize"]:
                errors.append(f"level {e['id']}: board size decreases")
            if DIFFICULTY_ORDER.index(p["difficulty"]) < DIFFICULTY_ORDER.index(prev["difficulty"]):
                errors.append(f"level {e['id']}: difficulty decreases")
        prev = p
        stats["solved"] += 1
        stats["arrows"] += len(p["arrows"])

    for root, _, files in os.walk(args.levels_dir):
        for name in files:
            fp = os.path.normpath(os.path.join(root, name))
            if name.startswith("level_") and fp not in listed:
                errors.append(f"orphan level file {fp}")

    if errors:
        print(f"FAILED: {len(errors)} problem(s)")
        for err in errors[:50]:
            print("  -", err)
        return 1
    print(f"OK: {stats['solved']} levels, {stats['arrows']} arrows, all structurally valid, solved and replayed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
