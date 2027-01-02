#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Writes ../src/zones.bin from the time zones of this PC, which come from the public IANA database.

Each line has the names of a zone, a tab, and its changes: seconds since the one before or since 1970, the offset, and the
offset without summer time if that is another one. After a bar there is the rule for all later years: both offsets, and for
the beginning of each the month, the week, the day and the second. All of it is packed, as in a ZIP file."""
import re
import struct
import zlib
from pathlib import Path

ROOT = Path('/usr/share/zoneinfo')


def rule(text):
    """The text that POSIX has for this: CET-1CEST,M3.5.0,M10.5.0/3"""
    name = r'(?:<[^>]+>|[A-Za-z]+)'
    time = r'[-+]?\d+(?::\d+){0,2}'
    found = re.fullmatch(f'{name}({time})(?:{name}({time})?,M(\\d+)\\.(\\d)\\.(\\d)(?:/({time}))?,M(\\d+)\\.(\\d)\\.(\\d)(?:/({time}))?)?', text)

    def seconds(text):
        sign = -1 if text[0] == '-' else 1
        parts = [int(part) for part in text.lstrip('+-').split(':')] + [0, 0]
        return sign * (parts[0] * 3600 + parts[1] * 60 + parts[2])
    standard = -seconds(found[1])
    if not found[3]:
        return None
    summer = -seconds(found[2]) if found[2] else standard + 3600
    return [standard, summer, *map(int, found.group(3, 4, 5)), seconds(found[6] or '2'), *map(int, found.group(7, 8, 9)), seconds(found[10] or '2')]


def read(data):
    def header(at):
        return struct.unpack('>4s16x6I', data[at:at + 44])[1:]
    a = header(0)
    at = 44 + a[3] * 5 + a[4] * 6 + a[5] + a[2] * 8 + a[1] + a[0]
    utc, standards, leaps, count, kinds, letters = header(at)
    at += 44
    times = struct.unpack(f'>{count}q', data[at:at + 8 * count])
    at += 8 * count
    which = data[at:at + count]
    at += count
    kinds = [struct.unpack('>i??', data[at + 6 * i:at + 6 * i + 5] + b'\0')[:2] for i in range(kinds)]
    tail = rule(data.rsplit(b'\n', 2)[1].decode())
    out, last, base = [], None, None
    for time, kind in [(None, 0), *zip(times, which)]:
        if time is not None and time < -1 << 40:
            continue
        offset, summer = kinds[kind]
        if not summer:
            base = offset
        # Most places add an hour. Ireland has its standard time in summer.
        now = offset, base if summer and base is not None and 0 < offset - base <= 7200 else offset - 3600 if summer and offset > 0 and base is None else offset if not summer else base
        if now == last:
            continue
        last = now
        if time is None:
            out = [(0, *now)]
        else:
            out.append((time, *now))
    if tail:
        # Years that the rule explains are left out, except for its first change.
        while len(out) > 3 and years(tail, out[-1][0]) and years(tail, out[-2][0]) and out[-1][0] - out[-2][0] < 32e6:
            out.pop()
    text, before = [], 0
    for i, (time, offset, base) in enumerate(out):
        words = ([time - before] if i else []) + [offset] + ([base] if base != offset else [])
        text.append(','.join(map(str, words)))
        before = time
    return ' '.join(text) + ('|' + ','.join(map(str, tail)) if tail else '')


def years(tail, time):
    """Whether the rule gives a change at this moment."""
    from datetime import date, datetime, timedelta, timezone
    year = (datetime(1970, 1, 1, tzinfo=timezone.utc) + timedelta(seconds=time + tail[0])).year
    for which in range(2):
        month, week, day, second = tail[2 + 4 * which:6 + 4 * which]
        first = date(year, month, 1)
        found = first + timedelta(days=(day - first.isoweekday()) % 7 + 7 * (week - 1))
        while found.month != month:
            found -= timedelta(days=7)
        if (found - date(1970, 1, 1)).days * 86400 + second - tail[which] == time:
            return True
    return False


zones = {}
for path in sorted(ROOT.rglob('*')):
    name = str(path.relative_to(ROOT))
    if path.is_file() and not re.match(r'(posix|right|Factory|localtime|posixrules|leap|SystemV)', name):
        data = path.read_bytes()
        if data[:4] == b'TZif':
            zones.setdefault(read(data), []).append(name)
lines = sorted(f"{' '.join(names)}\t{text}" for text, names in zones.items())
packer = zlib.compressobj(9, wbits=-15)
packed = packer.compress('\n'.join(lines).encode()) + packer.flush()
(Path(__file__).resolve().parents[1] / 'src/zones.bin').write_bytes(packed)
