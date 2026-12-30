#!/usr/bin/env python3
"""Copies the data built into Traxx 1.5.12 to JTraxx3's resources: palettes, fog maps, default pictures, sound lists
and the default pattern file.

    python3 scripts/extract-traxx-stock.py [path/to/Traxx]

Reads the `main` branch through git, whatever is checked out. The output is committed, so a build does not need this.
"""
import re
import subprocess
import sys
from pathlib import Path

TRAXX = Path(sys.argv[1] if len(sys.argv) > 1 else Path.home() / "dev" / "Traxx")
OUT = Path(__file__).resolve().parent.parent / "src/main/resources/com/mtm2/jtraxx/stock"

# palresid[] in TraxxDoc.cpp, in its order; the first byte of a fog map is an index into it.
PALETTES = [
    "tpark.act", "main_act.bin", "aztec_ac.bin", "junk_act.bin", "alaska_a.bin", "snake_ac.bin", "aussie_a.bin", "baja_act.bin",
    "rockqry_.bin", "summit1_.bin", "summit2_.bin", "summit3_.bin", "gravey_a.bin", "c98_act.bin", "war_act.bin", "metalcr3.bin",
]


def show(path):
    return subprocess.run(["git", "-C", str(TRAXX), "show", f"main:{path}"], check=True, capture_output=True).stdout


def header(path, size):
    """The bytes of a C array initialiser."""
    text = re.sub(r"/\*.*?\*/|//[^\n]*", "", show(path).decode("latin1"), flags=re.S)
    body = text[text.index("{") + 1:text.rindex("}")]
    data = bytes(int(v, 0) for v in re.findall(r"0[xX][0-9a-fA-F]+|\d+", body))
    assert len(data) == size, f"{path}: {len(data)} bytes, expected {size}"
    return data


def unpack(pairs):
    """A fog map stored as value, run length pairs."""
    out = bytearray()
    for i in range(0, len(pairs), 2):
        if len(out) >= 32768:
            break
        out += bytes([pairs[i]]) * pairs[i + 1]
    assert len(out) == 32768
    return bytes(out)


def save(name, data):
    path = OUT / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


for index, name in enumerate(PALETTES):
    data = show(f"Traxx/res/{name}")
    assert len(data) == 768, name
    save(f"palette/{index:02}.act", data)
save("palette/metalcr2.act", header("TrackPOD/Standard/metalcr2_act3.h", 768))
save("fog/tpark.map", unpack(show("Traxx/res/tpark_fo.bin")))
save("fog/metalcr2.map", header("TrackPOD/Standard/fog_metalcr2_map.h", 32768))
save("fog/metalcr2.mix", header("TrackPOD/Standard/fog_metalcr2_mix.h", 7936))
save("fog/default.fog", header("TrackPOD/Standard/fog_default_fog.h", 4096))
save("fog/default.lte", header("TrackPOD/Standard/fog_default_lte.h", 4096))
save("ui/browse.bmp", show("Traxx/res/def_brow.bin"))
save("ui/icon.bmp", show("Traxx/res/def_icon.bin"))
save("ui/stock-icons.bmp", show("Traxx/res/stockico.bmp"))
save("sounds.txt", show("Traxx/res/stocksnd.txt"))
save("sounds-continuous.txt", show("Traxx/res/stockcnt.txt"))
save("patterns.txp", show("Traxx/Patterns.txp"))
print(f"{sum(1 for p in OUT.rglob('*') if p.is_file())} files in {OUT}")
