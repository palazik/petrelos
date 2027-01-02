# SPDX-License-Identifier: GPL-3.0-or-later
from struct import pack
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import sys


def chunk(kind, header, data):
    return pack('<HHI', kind, 8 + len(header), 8 + len(header) + len(data)) + header + data


# Attributes of Android have numbers, and a list says which strings at the beginning are meant.
ATTRIBUTES = {'name': 0x01010003, 'label': 0x01010001, 'mimeType': 0x01010026, 'scheme': 0x01010027,
              'icon': 0x01010002, 'drawable': 0x01010199}
REFERENCE, COLOR = 1, 0x1c


def pool(strings):
    offsets = data = b''
    for s in strings:
        offsets += pack('<I', len(data))
        data += bytes([len(s)] * 2) + s.encode() + b'\0'
    return chunk(1, pack('<5I', len(strings), 0, 256, 28 + len(offsets), 0),
                 offsets + data + bytes(-len(data) % 4))


def document(build):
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
            # A number comes with its kind.
            raw, kind, value = (null, *v) if isinstance(v, tuple) else (index(v), 3, index(v))
            start += pack('<IIIHBBI', null, index(k), raw, 8, 0, kind, value)
        return chunk(258, head, start) + body + chunk(259, head, name)

    tree = build(tag)
    numbers = chunk(0x180, b'', pack(f'<{len(ATTRIBUTES)}I', *ATTRIBUTES.values()))
    return chunk(3, b'', pool(strings) + numbers + tree)


def manifest(tag, activity):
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
    icon = {'icon': (REFERENCE, 0x7f010000)} if activity == 'Counter' else {}
    return tag('manifest', tag('application', tag('activity', intent, name='.' + activity)
                               + (tag('service', name='.Talks$Beat') if activity == 'Talks' else b''),
                               label=activity, **icon), package='test')


def resources(file):
    """A table with one thing in it: the icon, which is in that file."""
    kinds, names = pool(['drawable']), pool(['icon'])
    spec = chunk(0x202, pack('<4BI', 1, 0, 0, 0, 1), pack('<I', 0))
    config = pack('<I', 64) + bytes(60)
    entry = pack('<HHI', 8, 0, 0) + pack('<HBBI', 8, 0, 3, 0)
    icon = chunk(0x201, pack('<4BII', 1, 0, 0, 0, 1, 20 + len(config) + 4) + config, pack('<I', 0) + entry)
    head = pack('<I', 0x7f) + 'test'.encode('utf-16le').ljust(256, b'\0') + pack('<5I', 288, 1, 288 + len(kinds), 1, 0)
    return chunk(2, pack('<I', 1), pool([file]) + chunk(0x200, head, kinds + names + spec + icon))


def icon(tag):
    """One that leaves its shape to the system, and is simply blue."""
    return tag('adaptive-icon', tag('background', drawable=(COLOR, 0xff204060)))


for activity in sys.argv[1:]:
    with ZipFile(activity + '.apk', 'w') as apk:
        apk.writestr(ZipInfo('AndroidManifest.xml'), document(lambda tag: manifest(tag, activity)), ZIP_DEFLATED)
        if activity == 'Counter':
            apk.writestr(ZipInfo('resources.arsc'), resources('res/icon.xml'), ZIP_DEFLATED)
            apk.writestr(ZipInfo('res/icon.xml'), document(icon), ZIP_DEFLATED)
        if activity != 'Sample':
            apk.writestr(ZipInfo('classes.dex'), Path(f'build/{activity}/classes.dex').read_bytes())
