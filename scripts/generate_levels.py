#!/usr/bin/env python3
"""Regenerates the level catalogue with the Kotlin engine (single source of truth for rules),
then validates it with the independent Python checker.

Usage: python3 scripts/generate_levels.py [--count 1000]
"""
import argparse
import os
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--count", type=int, default=1000)
    args = ap.parse_args()
    gradlew = os.path.join(ROOT, "gradlew.bat" if os.name == "nt" else "gradlew")
    subprocess.check_call([gradlew, ":core:engine:generateLevels", f"-PlevelCount={args.count}"], cwd=ROOT)
    return subprocess.call([sys.executable, os.path.join(ROOT, "scripts", "validate_levels.py"),
                            os.path.join(ROOT, "app/src/main/assets/levels"), "--min-levels", str(args.count)])


if __name__ == "__main__":
    sys.exit(main())
