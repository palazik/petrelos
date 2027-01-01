# SPDX-License-Identifier: GPL-3.0-or-later
from struct import pack
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import sys


def chunk(kind, header, data):
    return pack('<HHI', kind, 8 + len(header), 8 + len(header) + len(data)) + header + data


def manifest(activity):
    strings = []
    def index(s):
        if s not in strings:
            strings.append(s)
        return strings.index(s)

    def tag(key, body=b'', **attrs):
        null = 0xffffffff
        head = pack('<II', 1, null)
        name = pack('<II', null, index(key))
        start = name + pack('<6H', 20, 20, len(attrs), 0, 0, 0)
        for k, v in attrs.items():
            start += pack('<IIIHBBI', null, index(k), index(v), 8, 0, 3, index(v))
        return chunk(258, head, start) + body + chunk(259, head, name)

    intent = tag('intent-filter', tag('action', name='android.intent.action.MAIN')
                 + tag('category', name='android.intent.category.LAUNCHER'))
    tree = tag('manifest', tag('application', tag('activity', intent, name='.' + activity),
                               label=activity), package='test')
    offsets = data = b''
    for s in strings:
        offsets += pack('<I', len(data))
        data += bytes([len(s)] * 2) + s.encode() + b'\0'
    pool = chunk(1, pack('<5I', len(strings), 0, 256, 28 + len(offsets), 0),
                 offsets + data + bytes(-len(data) % 4))
    return chunk(3, b'', pool + tree)


for activity in sys.argv[1:]:
    with ZipFile(activity + '.apk', 'w') as apk:
        apk.writestr(ZipInfo('AndroidManifest.xml'), manifest(activity), ZIP_DEFLATED)
        if activity != 'Sample':
            apk.writestr(ZipInfo('classes.dex'), Path(f'build/{activity}/classes.dex').read_bytes())
