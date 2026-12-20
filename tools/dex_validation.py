#!/usr/bin/env python3
"""DEX header and ordered-ID validation, including real MUTF-8/UTF-16 ordering.

A correct checksum is NOT enough. Android ART rejects a DEX with unsorted
string_ids even if its SHA-1 and Adler32 headers were recomputed correctly.
"""
import hashlib
import struct
import zlib


def uleb128(data, offset):
    value = 0
    for shift in range(0, 35, 7):
        b = data[offset]
        offset += 1
        value |= (b & 0x7f) << shift
        if not b & 0x80:
            return value, offset
    raise ValueError('Invalid DEX ULEB128')


def mutf8_units(data, offset):
    expected, offset = uleb128(data, offset)
    units = []
    while data[offset] != 0:
        b = data[offset]
        offset += 1
        if b < 0x80:
            units.append(b)
        elif b & 0xe0 == 0xc0:
            b2 = data[offset]
            offset += 1
            if b2 & 0xc0 != 0x80:
                raise ValueError('Invalid DEX MUTF-8 continuation')
            units.append(((b & 0x1f) << 6) | (b2 & 0x3f))
        elif b & 0xf0 == 0xe0:
            b2, b3 = data[offset:offset + 2]
            offset += 2
            if b2 & 0xc0 != 0x80 or b3 & 0xc0 != 0x80:
                raise ValueError('Invalid DEX MUTF-8 continuation')
            units.append(((b & 0xf) << 12) | ((b2 & 0x3f) << 6) | (b3 & 0x3f))
        else:
            raise ValueError('Invalid DEX MUTF-8 leading byte')
    if len(units) != expected:
        raise ValueError('DEX string UTF-16 length mismatch')
    return tuple(units)


def units_text(units):
    return b''.join(struct.pack('>H', u) for u in units).decode('utf-16-be', 'surrogatepass')


def validate_dex(data):
    if data[:8] not in [b'dex\n035\0', b'dex\n037\0', b'dex\n038\0', b'dex\n039\0', b'dex\n040\0']:
        raise ValueError('Unsupported/invalid DEX magic')
    if struct.unpack_from('<I', data, 32)[0] != len(data):
        raise ValueError('DEX file length mismatch')
    if data[12:32] != hashlib.sha1(data[32:]).digest():
        raise ValueError('DEX SHA-1 mismatch')
    if struct.unpack_from('<I', data, 8)[0] != zlib.adler32(data[12:]) & 0xffffffff:
        raise ValueError('DEX Adler32 mismatch')
    count, offset = struct.unpack_from('<II', data, 56)
    strings = []
    previous = None
    for i in range(count):
        p = struct.unpack_from('<I', data, offset + i * 4)[0]
        current = mutf8_units(data, p)
        if previous is not None and previous >= current:
            raise ValueError('Out-of-order string_ids at %d: %r then %r' % (i, units_text(previous), units_text(current)))
        strings.append(units_text(current))
        previous = current
    type_count, type_offset = struct.unpack_from('<II', data, 64)
    type_indices = [struct.unpack_from('<I', data, type_offset + 4 * i)[0] for i in range(type_count)]
    if any(i >= len(strings) for i in type_indices) or any(a >= b for a, b in zip(type_indices, type_indices[1:])):
        raise ValueError('Invalid/out-of-order type_ids')
    types = [strings[i] for i in type_indices]
    class_count, class_offset = struct.unpack_from('<II', data, 96)
    classes = [types[struct.unpack_from('<I', data, class_offset + 32 * i)[0]] for i in range(class_count)]
    return strings, classes
