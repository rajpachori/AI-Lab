#!/usr/bin/env python3
"""Write the verify job's markdown summary to stdout (D104).

Reads the same files the dashboard reads, which is the point: CI and the local page
report the same numbers because they parse the same artefacts. Nothing here talks to a
network and nothing needs a token.

Usage:
    python3 tools/verify-summary.py <build-dir>
Appends to GITHUB_STEP_SUMMARY by the caller, so it prints a valid markdown fragment.
"""

import glob
import json
import os
import re
import sys
import xml.etree.ElementTree as ET


def read_text(path):
    try:
        with open(path, encoding="utf-8", errors="replace") as handle:
            return handle.read()
    except OSError:
        return None


def tests(build):
    files = sorted(glob.glob(os.path.join(build, "test-results", "testDebugUnitTest", "*.xml")))
    if not files:
        return None
    total = failures = errors = skipped = 0
    slowest = (0.0, "")
    for path in files:
        try:
            suite = ET.parse(path).getroot()
        except ET.ParseError:
            continue
        if suite.tag != "testsuite":
            suite = suite.find("testsuite")
        if suite is None:
            continue
        total += int(suite.get("tests", 0))
        failures += int(suite.get("failures", 0))
        errors += int(suite.get("errors", 0))
        skipped += int(suite.get("skipped", 0))
        seconds = float(suite.get("time", 0) or 0)
        name = (suite.get("name") or "").split(".")[-1]
        if seconds > slowest[0]:
            slowest = (seconds, name)
    return {
        "total": total,
        "failures": failures,
        "errors": errors,
        "skipped": skipped,
        "suites": len(files),
        "slowest": slowest,
    }


def ktlint(build):
    files = sorted(glob.glob(os.path.join(build, "reports", "ktlint", "*", "*.txt")))
    files = [f for f in files if "Check" in os.path.basename(os.path.dirname(f))]
    if not files:
        return None
    violations = 0
    for path in files:
        text = read_text(path) or ""
        violations += text.count("standard:")
    return {"violations": violations, "reports": len(files)}


def lint(build):
    text = read_text(
        os.path.join(
            build,
            "intermediates",
            "lint_intermediate_text_report",
            "debug",
            "lintReportDebug",
            "lint-results-debug.txt",
        )
    )
    if text is None:
        return None
    errors = 0
    baselined = 0
    filtered = re.search(r"(\d+)\s+warnings were filtered", text)
    if filtered:
        baselined = int(filtered.group(1))
    if "Lint found" in text and " error" in text:
        tail = text[text.find("Lint found"):]
        word = tail.split("Lint found", 1)[1].strip().split(" ", 1)[0]
        if word.isdigit():
            errors = int(word)
    verdict = "no new issues" if ("No errors or warnings" in text or "Lint found no new issues" in text) else f"{errors} error(s)"
    return {"errors": errors, "baselined": baselined, "verdict": verdict}


def apk(build):
    meta = read_text(os.path.join(build, "outputs", "apk", "debug", "output-metadata.json"))
    path = os.path.join(build, "outputs", "apk", "debug", "app-debug.apk")
    if meta is None or not os.path.exists(path):
        return None
    try:
        data = json.loads(meta)
        element = (data.get("elements") or [{}])[0]
        name = element.get("versionName", data.get("versionName", "?"))
        code = element.get("versionCode", data.get("versionCode", "?"))
    except (ValueError, IndexError):
        name, code = "?", "?"
    return {"versionName": name, "versionCode": code, "mb": os.path.getsize(path) / (1024 * 1024)}


def mark(ok):
    return "pass" if ok else "**FAIL**"


def main():
    if len(sys.argv) < 2:
        print("usage: verify-summary.py <build-dir>", file=sys.stderr)
        return 2
    build = sys.argv[1]

    print("## Verify summary\n")
    print("| Gate | Result | Detail |")
    print("| --- | --- | --- |")

    t = tests(build)
    if t is None:
        print("| Unit tests | - | no results |")
    else:
        ok = t["failures"] == 0 and t["errors"] == 0
        detail = f"{t['suites']} suites"
        if t["skipped"]:
            detail += f", {t['skipped']} skipped"
        if t["slowest"][1]:
            detail += f", slowest {t['slowest'][1]} {t['slowest'][0]:.2f}s"
        print(f"| Unit tests | {mark(ok)} | {t['total']} tests, {t['failures']} failures - {detail} |")

    k = ktlint(build)
    if k is None:
        print("| Formatting (ktlint) | - | no report |")
    else:
        print(f"| Formatting (ktlint) | {mark(k['violations'] == 0)} | {k['violations']} violations across {k['reports']} source sets |")

    l = lint(build)
    if l is None:
        print("| Android Lint | - | no report |")
    else:
        print(f"| Android Lint | {mark(l['errors'] == 0)} | {l['verdict']}, {l['baselined']} baselined |")

    a = apk(build)
    if a is None:
        print("| Debug APK | - | not built |")
    else:
        print(f"| Debug APK | pass | v{a['versionName']} (code {a['versionCode']}), {a['mb']:.1f} MB |")

    print()
    print("Reports are attached to this run as artefacts, and the same numbers render on the")
    print("local page generated by `tools/dashboard.ps1`.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
