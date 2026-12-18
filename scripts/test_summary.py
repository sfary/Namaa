#!/usr/bin/env python3
"""Prints every JUnit test case found under the given directories with its outcome, then totals.

Used by CI so test evidence is visible in the job log itself.
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET

roots = sys.argv[1:] or ["."]
total = failed = skipped = 0
for root in roots:
    for path in sorted(glob.glob(os.path.join(root, "**", "*.xml"), recursive=True)):
        try:
            tree = ET.parse(path)
        except ET.ParseError:
            continue
        suites = [tree.getroot()] if tree.getroot().tag == "testsuite" else tree.getroot().findall("testsuite")
        for suite in suites:
            for case in suite.findall("testcase"):
                total += 1
                problem = case.find("failure") if case.find("failure") is not None else case.find("error")
                if problem is not None:
                    status = "FAILED"; failed += 1
                    detail = (problem.get("message") or problem.text or "").strip().splitlines()[:12]
                elif case.find("skipped") is not None:
                    status = "SKIPPED"; skipped += 1
                else:
                    status = "PASSED"
                print(f"{status:8} {case.get('classname')}.{case.get('name')} ({case.get('time')}s)")
                if status == "FAILED":
                    for line in detail:
                        print("         | " + line)
print(f"TOTAL {total} tests, {total - failed - skipped} passed, {failed} failed, {skipped} skipped")
sys.exit(1 if failed else 0)
