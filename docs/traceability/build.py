"""Writes docs/traceability.md from checklist.txt and evidence.tsv. Run: python3 docs/traceability/build.py

Each line of evidence.tsv is: ids | status | where it is built | what proves it, or the reason.
ids is a list such as 17-33,40. A later line replaces an earlier one for the same id.
"""
import re
from collections import Counter
from pathlib import Path

HERE = Path(__file__).parent
STATUSES = ['DONE', 'PARTIAL', 'MISSING', 'BLOCKED', 'NOT APPLICABLE']
found = {}
for line in (HERE / 'evidence.tsv').read_text().splitlines():
    if not line.strip() or line.startswith('#'):
        continue
    ids, status, where, proof = (part.strip() for part in line.split('|'))
    assert status in STATUSES, line
    for part in ids.split(','):
        first, _, last = part.partition('-')
        for number in range(int(first), int(last or first) + 1):
            found[number] = (status, where, proof)

out, total, sections, name = [], Counter(), [], None
rows = 0
for line in (HERE / 'checklist.txt').read_text().splitlines():
    match = re.match(r'(\d+) (.*)', line)
    if match:
        number, text = int(match[1]), match[2]
        status, where, proof = found[number]
        total[status] += 1
        sections[-1][1][status] += 1
        if not rows:
            out.append('\n| ID | Requirement | Status | Built in | Evidence or reason |\n| --- | --- | --- | --- | --- |')
        rows += 1
        out.append(f'| {number} | {text.replace("|", "/")} | {status} | {where} | {proof} |')
    elif line.startswith('#'):
        if line.startswith('## '):
            sections.append((line[3:], Counter()))
        if not line.startswith('# '):
            out.append('\n' + line)
        rows = 0

count = sum(total.values())
head = ['# Traceability matrix', '',
        'Every item of the acceptance checklist, numbered from 1 to 847 in the order of the file. '
        'This page is generated; edit `traceability/evidence.tsv` and run `python3 docs/traceability/build.py`.', '',
        'DONE needs code and a passing check. NOT APPLICABLE is used only where the owner chose something else or the '
        'item starts with a condition that is not met. BLOCKED needs something only the owner or a real service can give.',
        '', '| Status | Items | Share |', '| --- | --- | --- |']
head += [f'| {status} | {total[status]} | {total[status] / count:.1%} |' for status in STATUSES]
head += [f'| All | {count} | |', '', '| Section | ' + ' | '.join(STATUSES) + ' |', '| --- |' + ' --- |' * 5]
head += [f'| {title} | ' + ' | '.join(str(counts[status]) for status in STATUSES) + ' |'
         for title, counts in sections if counts]
(HERE.parent / 'traceability.md').write_text('\n'.join(head + out) + '\n')
print(dict(total), count)
