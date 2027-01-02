# SPDX-License-Identifier: GPL-3.0-or-later
from struct import pack
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import sys


def chunk(kind, header, data):
    return pack('<HHI', kind, 8 + len(header), 8 + len(header) + len(data)) + header + data


# Attributes of Android have numbers, and a list says which strings at the beginning are meant.
ATTRIBUTES = {'name': 0x01010003, 'label': 0x01010001, 'mimeType': 0x01010026, 'scheme': 0x01010027}


def manifest(activity):
    strings = list(ATTRIBUTES)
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
    if activity == 'Talks':
        default = tag('category', name='android.intent.category.DEFAULT')
        intent += tag('intent-filter', tag('action', name='android.intent.action.VIEW') + default
                      + tag('data', mimeType='text/*'))
        intent += tag('intent-filter', tag('action', name='android.intent.action.SEND') + default
                      + tag('data', mimeType='image/png'))
        # Neither of these is for files.
        intent += tag('intent-filter', tag('action', name='android.intent.action.VIEW') + default
                      + tag('data', mimeType='video/*', scheme='https'))
        intent += tag('intent-filter', tag('action', name='test.PRIVATE') + default
                      + tag('data', mimeType='audio/*'))
    tree = tag('manifest', tag('application', tag('activity', intent, name='.' + activity)
                               + (tag('service', name='.Talks$Beat') if activity == 'Talks' else b''),
                               label=activity), package='test')
    offsets = data = b''
    for s in strings:
        offsets += pack('<I', len(data))
        data += bytes([len(s)] * 2) + s.encode() + b'\0'
    pool = chunk(1, pack('<5I', len(strings), 0, 256, 28 + len(offsets), 0),
                 offsets + data + bytes(-len(data) % 4))
    numbers = chunk(0x180, b'', pack(f'<{len(ATTRIBUTES)}I', *ATTRIBUTES.values()))
    return chunk(3, b'', pool + numbers + tree)


for activity in sys.argv[1:]:
    with ZipFile(activity + '.apk', 'w') as apk:
        apk.writestr(ZipInfo('AndroidManifest.xml'), manifest(activity), ZIP_DEFLATED)
        if activity != 'Sample':
            apk.writestr(ZipInfo('classes.dex'), Path(f'build/{activity}/classes.dex').read_bytes())
