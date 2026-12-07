#!/usr/bin/env python3
"""Pack the 16 rendered slide PNGs full-bleed into 16:9 PPTX."""

import sys
from pathlib import Path
from pptx import Presentation
from pptx.util import Inches

OUT_PPTX = Path(__file__).resolve().parent / "在线练习与错题复习系统-答辩汇报.pptx"


def main() -> None:
    if len(sys.argv) < 2:
        raise SystemExit("Usage: pack_pptx.py <slides-dir>")
    slides_dir = Path(sys.argv[1])
    pngs = sorted(slides_dir.glob("slide-*.png"))
    if len(pngs) != 16:
        raise RuntimeError(f"Expected 16 slide PNGs, found {len(pngs)} in {slides_dir}")

    prs = Presentation()
    prs.slide_width = Inches(13.333)
    prs.slide_height = Inches(7.5)
    blank = prs.slide_layouts[6]

    for p in pngs:
        s = prs.slides.add_slide(blank)
        s.shapes.add_picture(str(p), Inches(0), Inches(0), width=Inches(13.333), height=Inches(7.5))

    prs.save(str(OUT_PPTX))
    print(f"OK: packed {len(prs.slides)} slides -> {OUT_PPTX}")


if __name__ == "__main__":
    main()
