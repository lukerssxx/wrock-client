#!/usr/bin/env python3
"""Convert a CFF-based OpenType font (.otf) to TrueType (.ttf).

Minecraft's TTF font provider rejects CFF outlines, so the bundled Inter fonts
(assets/wrock/font/) were converted with this: cubic curves become quadratic
ones (fontTools' cu2qu), glyph metrics are kept.

Requires fontTools:  pip install fonttools
Usage:               python3 tools/otf2ttf.py Inter-Regular.otf Inter-Regular.ttf
"""
import sys
from fontTools.ttLib import TTFont, newTable
from fontTools.pens.cu2quPen import Cu2QuPen
from fontTools.pens.ttGlyphPen import TTGlyphPen

def convert(src, dst):
    f = TTFont(src)
    assert f.sfntVersion == "OTTO"
    order = f.getGlyphOrder()
    gs = f.getGlyphSet()
    glyphs = {}
    for name in order:
        pen = TTGlyphPen(gs)
        gs[name].draw(Cu2QuPen(pen, 1.0, reverse_direction=True))
        glyphs[name] = pen.glyph()
    f["loca"] = newTable("loca")
    f["glyf"] = glyf = newTable("glyf")
    glyf.glyphOrder = order
    glyf.glyphs = glyphs
    del f["CFF "]
    if "VORG" in f:
        del f["VORG"]
    glyf.compile(f)
    hmtx = f["hmtx"]
    for name, g in glyf.glyphs.items():
        if hasattr(g, "xMin"):
            hmtx[name] = (hmtx[name][0], g.xMin)
    maxp = newTable("maxp")
    maxp.tableVersion = 0x00010000
    maxp.maxZones = 1
    for k in ("maxTwilightPoints", "maxStorage", "maxFunctionDefs", "maxInstructionDefs",
              "maxStackElements", "maxSizeOfInstructions"):
        setattr(maxp, k, 0)
    maxp.maxComponentElements = max([len(getattr(g, "components", []) or []) for g in glyphs.values()] + [0])
    f["maxp"] = maxp
    post = f["post"]
    post.formatType = 2.0
    post.extraNames = []
    post.mapping = {}
    post.glyphOrder = order
    f.sfntVersion = "\x00\x01\x00\x00"
    f.save(dst)
    print(dst, "ok")

convert(sys.argv[1], sys.argv[2])
