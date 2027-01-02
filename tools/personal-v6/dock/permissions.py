"""Insert the permissions used by the system controls into v6's compiled manifest.

Preserve every old attribute and resource reference. Older Android versions need
the three legacy declarations to switch radios. Newer Android owns the switches.
"""
from bisect import bisect_left
from struct import pack, pack_into, unpack_from

CONTROLS = {
    "ACCESS_NETWORK_STATE": None, "ACCESS_WIFI_STATE": None,
    "CHANGE_WIFI_STATE": 28, "BLUETOOTH": 30, "BLUETOOTH_ADMIN": 30,
    "BLUETOOTH_CONNECT": None, "ACCESS_COARSE_LOCATION": None, "ACCESS_FINE_LOCATION": None,
}
MAX_SDK = 0x01010271  # android.R.attr.maxSdkVersion
NONE = 0xffffffff


def chunks(data):
    offset = 8
    while offset < len(data):
        kind, header, length = unpack_from('<HHI', data, offset)
        assert length >= header >= 8 and offset + length <= len(data)
        yield kind, bytearray(data[offset:offset + length])
        offset += length


def with_controls(data):
    parts = iter(chunks(data))
    kind, pool = next(parts)
    # String pool in the pinned base APK is unstyled, unsorted UTF-16.
    count, styles, flags, start, style_offset = unpack_from('<5I', pool, 8)
    assert kind == 1 and not (styles or flags or style_offset) and start == 28 + count * 4
    offsets = list(unpack_from(f'<{count}I', pool, 28))
    strings = pool[start:]
    kind, resources = next(parts)
    assert kind == 0x180
    ids = list(unpack_from(f'<{(len(resources) - 8) // 4}I', resources, 8))
    assert ids == sorted(ids) and MAX_SDK not in ids
    limit = bisect_left(ids, MAX_SDK)
    ids.insert(limit, MAX_SDK)
    names = ["android.permission." + name for name in CONTROLS]
    for i, value in enumerate(["maxSdkVersion", *names]):
        encoded = value.encode('utf-16le')
        assert encoded not in pool
        offsets.insert(limit if not i else len(offsets), len(strings))
        strings += pack('<H', len(value)) + encoded + b'\0\0'
    strings += b'\0' * (-len(strings) % 4)
    start = 28 + 4 * len(offsets)
    result = bytearray(data[:8])
    result += pack('<HH6I', 1, 28, start + len(strings), len(offsets), 0, 0, start, 0)
    result += pack(f'<{len(offsets)}I', *offsets) + strings
    result += pack('<HHI', 0x180, 8, 8 + 4 * len(ids)) + pack(f'<{len(ids)}I', *ids)

    # Inserting one resource name shifts subsequent string indices by one.
    # Only TYPE_STRING values address this pool. Integer and resource values do not.
    def shift(node, pos):
        index, = unpack_from('<I', node, pos)
        if limit <= index < count:
            pack_into('<I', node, pos, index + 1)
            return index + 1
        assert index < count or index == NONE
        return index

    def value(index):
        off = offsets[index]
        size, = unpack_from('<H', strings, off)
        return strings[off+2:off+2+2*size].decode('utf-16le')

    inserted = False
    for kind, node in parts:
        assert kind in (0x100, 0x101, 0x102, 0x103)
        shift(node, 12)  # comment
        shift(node, 16)  # namespace or prefix
        name = shift(node, 20)
        if kind == 0x102:
            first, stride, size = unpack_from('<3H', node, 24)
            assert (first, stride) == (20, 20)
            for at in range(36, 36 + size * stride, stride):
                shift(node, at)
                shift(node, at + 4)
                shift(node, at + 8)
                if node[at + 15] == 3:
                    shift(node, at + 16)
            if not inserted and value(name) == 'uses-permission':
                assert size == 1 and ids[unpack_from('<I', node, 40)[0]] == 0x01010003
                namespace, = unpack_from('<I', node, 36)
                for i, maximum in enumerate(CONTROLS.values(), count + 1):
                    entry = node.copy()
                    pack_into('<I', entry, 44, i)
                    pack_into('<I', entry, 52, i)
                    if maximum is not None:
                        pack_into('<H', entry, 28, 2)
                        entry += pack('<IIIHBBI', namespace, limit, NONE, 8, 0, 0x10, maximum)
                        pack_into('<I', entry, 4, len(entry))
                    result += entry + pack('<HH5I', 0x103, 16, 24, 31, NONE, NONE, name)
                inserted = True
        result += node
    assert inserted
    pack_into('<I', result, 4, len(result))
    return bytes(result)
