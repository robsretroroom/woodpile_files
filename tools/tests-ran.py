#!/usr/bin/env python3
"""tests-ran.py <sources> <results>: every test class that is in the sources has to be in the results, and no test may have been skipped."""
import glob, os, re, sys
import xml.etree.ElementTree as X
want = {re.search(r'^class (\w+)', s, re.M).group(1) for f in glob.glob(sys.argv[1] + '/**/*Test.kt', recursive=True) for s in [open(f).read()] if '@Test' in s}
got, n, bad, left, t = {}, 0, 0, 0, 0.0
for f in glob.glob(sys.argv[2] + '/*.xml'):
    r = X.parse(f).getroot(); c = r.get('name').split('.')[-1]; got[c] = int(r.get('tests')); n += got[c]; bad += int(r.get('failures')) + int(r.get('errors')); left += int(r.get('skipped')); t = max(t, float(r.get('time')))
    print(f'{c}: {r.get("tests")} tests, {r.get("failures")} failed, {r.get("skipped")} skipped, {float(r.get("time")):.0f} s')
gone = sorted(want - got.keys())
print(f'::notice::{n - bad - left} tests passed, {bad} failed, {left} skipped, in {len(got)} classes')
if gone: print('::error::These test classes did not run: ' + ', '.join(gone))
if left: print(f'::error::{left} tests were skipped')
sys.exit(1 if gone or left else 0)
