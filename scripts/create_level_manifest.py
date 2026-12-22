#!/usr/bin/env python3
"""Rebuilds manifest.json from the level files on disk (e.g. after hand-editing levels).

`verified` is set to true only for levels that pass scripts/validate_levels.py checks.
Usage: python3 scripts/create_level_manifest.py [levels_dir]
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from validate_levels import replay, solve, structural_problems  # noqa: E402


def main():
    levels_dir = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/levels"
    found = []
    for root, _, files in os.walk(levels_dir):
        for name in files:
            if name.startswith("level_") and name.endswith(".json"):
                fp = os.path.join(root, name)
                with open(fp, encoding="utf-8") as f:
                    p = json.load(f)
                ok = not structural_problems(p)
                order = solve(p) if ok else None
                verified = bool(order) and replay(p, order)
                found.append({
                    "id": p["id"],
                    "file": os.path.relpath(fp, levels_dir).replace(os.sep, "/"),
                    "verified": verified,
                    "generatorVersion": p.get("generatorVersion", 1),
                })
    found.sort(key=lambda e: e["id"])
    versions = {e.pop("generatorVersion") for e in found}
    manifest_path = os.path.join(levels_dir, "manifest.json")
    version = 1
    if os.path.exists(manifest_path):
        with open(manifest_path, encoding="utf-8") as f:
            version = json.load(f).get("catalogueVersion", 1)
    lines = ["{", f'  "catalogueVersion": {version},', f'  "totalLevels": {len(found)},',
             f'  "generatorVersion": {max(versions) if versions else 1},', '  "levels": [']
    for i, e in enumerate(found):
        sep = "," if i < len(found) - 1 else ""
        lines.append("    " + json.dumps(e, separators=(",", ":")) + sep)
    lines += ["  ]", "}"]
    with open(manifest_path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    bad = [e["id"] for e in found if not e["verified"]]
    print(f"Wrote {manifest_path}: {len(found)} levels, {len(bad)} failed verification {bad[:20]}")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
