"""
Turns the Komyuter illustrations (the SVGs beside this script) into the
ImageVectors both Android apps draw. Re-run it whenever an SVG changes; never
edit the generated Kotlin by hand.

    python design/art/build_art.py          # from the repo root; standard library only

Writes:
    android/core/designsystem/src/main/java/com/patulod/core/designsystem/PatulodArt.kt

The SVGs use a small subset, and the script refuses anything outside it so a
drawing never silently loses a part: <path>, <circle>, <ellipse> and <rect>
(with rx), filled or stroked with a hex colour, an optional opacity, round
caps and joins, and <g transform="rotate(a x y)">. No gradients, no dashes.
"""

from __future__ import annotations

import re
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
HERE = ROOT / "design/art"
KOTLIN = ROOT / "android/core/designsystem/src/main/java/com/patulod/core/designsystem/PatulodArt.kt"

# file: (Kotlin name, what it is for)
ART = {
    "scooter.svg": ("Scooter", "An automatic scooter, side view: rides, the rider's vehicle, the ride hero and the trip summary."),
    "parcel.svg": ("Parcel", "Errand category: deliver a parcel or documents."),
    "pabili.svg": ("Pabili", "Errand category: buy groceries or items for the customer."),
    "food.svg": ("Food", "Errand category: pick up food from a restaurant."),
    "queueing.svg": ("Queueing", "Errand category: wait in line for the customer."),
    "custom.svg": ("Custom", "Errand category: anything else the customer describes."),
}

SVG = "{http://www.w3.org/2000/svg}"


def num(value: str) -> str:
    """A float literal for Kotlin: 12 -> 12f, .5 -> 0.5f."""
    f = float(value)
    text = ("%.3f" % f).rstrip("0").rstrip(".")
    return (text if text not in ("", "-0") else "0") + "f"


def colour(value: str) -> str:
    value = value.strip()
    if not re.fullmatch(r"#[0-9a-fA-F]{3}|#[0-9a-fA-F]{6}", value):
        raise SystemExit(f"Only hex colours are supported, not {value!r}")
    hexpart = value[1:]
    if len(hexpart) == 3:
        hexpart = "".join(c * 2 for c in hexpart)
    return "0xFF" + hexpart.upper()


def circle_path(cx: float, cy: float, rx: float, ry: float) -> str:
    return (
        f"M{cx - rx:g} {cy:g}"
        f"a{rx:g} {ry:g} 0 1 0 {2 * rx:g} 0"
        f"a{rx:g} {ry:g} 0 1 0 {-2 * rx:g} 0Z"
    )


def rect_path(x: float, y: float, w: float, h: float, r: float) -> str:
    r = min(r, w / 2, h / 2)
    if r <= 0:
        return f"M{x:g} {y:g}h{w:g}v{h:g}h{-w:g}Z"
    return (
        f"M{x + r:g} {y:g}h{w - 2 * r:g}a{r:g} {r:g} 0 0 1 {r:g} {r:g}"
        f"v{h - 2 * r:g}a{r:g} {r:g} 0 0 1 {-r:g} {r:g}"
        f"h{-(w - 2 * r):g}a{r:g} {r:g} 0 0 1 {-r:g} {-r:g}"
        f"v{-(h - 2 * r):g}a{r:g} {r:g} 0 0 1 {r:g} {-r:g}Z"
    )


def path_data(el: ET.Element) -> str:
    tag = el.tag.replace(SVG, "")
    a = el.attrib
    if tag == "path":
        return " ".join(a["d"].split())
    if tag == "circle":
        r = float(a["r"])
        return circle_path(float(a["cx"]), float(a["cy"]), r, r)
    if tag == "ellipse":
        return circle_path(float(a["cx"]), float(a["cy"]), float(a["rx"]), float(a["ry"]))
    if tag == "rect":
        return rect_path(float(a.get("x", 0)), float(a.get("y", 0)), float(a["width"]), float(a["height"]), float(a.get("rx", 0)))
    raise SystemExit(f"Unsupported element <{tag}>")


def shape(el: ET.Element, indent: str) -> list[str]:
    a = el.attrib
    for unsupported in ("stroke-dasharray", "transform", "style", "class"):
        if unsupported in a:
            raise SystemExit(f"Unsupported attribute {unsupported} on <{el.tag}>")
    d = path_data(el)
    alpha = a.get("opacity")
    lines = []
    # A stroked line with no fill of its own is just the line (an open path fills nothing in SVG either).
    fill = a.get("fill", "none" if "stroke" in a else "#000000")
    if fill != "none":
        args = f"{colour(fill)}, \"{d}\""
        if alpha is not None:
            args += f", alpha = {num(alpha)}"
        lines.append(f"{indent}fill({args})")
    if "stroke" in a and a["stroke"] != "none":
        args = f"{colour(a['stroke'])}, {num(a.get('stroke-width', '1'))}, \"{d}\""
        if alpha is not None:
            args += f", alpha = {num(alpha)}"
        lines.append(f"{indent}stroke({args})")
    return lines


def walk(parent: ET.Element, indent: str) -> list[str]:
    lines = []
    for el in parent:
        tag = el.tag.replace(SVG, "")
        if tag == "title":
            continue
        if tag == "g":
            match = re.fullmatch(r"\s*rotate\(\s*(-?[\d.]+)\s+(-?[\d.]+)\s+(-?[\d.]+)\s*\)\s*", el.attrib.get("transform", ""))
            if not match:
                raise SystemExit("A <g> needs transform=\"rotate(a x y)\"")
            angle, px, py = match.groups()
            lines.append(f"{indent}rotated({num(angle)}, {num(px)}, {num(py)}) {{")
            lines += walk(el, indent + "    ")
            lines.append(f"{indent}}}")
        else:
            lines += shape(el, indent)
    return lines


def main() -> None:
    out = [
        "// Generated by design/art/build_art.py from design/art/*.svg. Do not edit by hand.",
        "package com.patulod.core.designsystem",
        "",
        "import androidx.compose.ui.graphics.Color",
        "import androidx.compose.ui.graphics.SolidColor",
        "import androidx.compose.ui.graphics.StrokeCap",
        "import androidx.compose.ui.graphics.StrokeJoin",
        "import androidx.compose.ui.graphics.vector.ImageVector",
        "import androidx.compose.ui.graphics.vector.addPathNodes",
        "import androidx.compose.ui.unit.dp",
        "",
        "/**",
        " * Komyuter's illustrations: flat, full-colour drawings for tiles, the ride",
        " * hero, the rider's card and the trip summary. They are pictures, not icons:",
        " * draw them with `Image`, never tint them. To change one, change its SVG in",
        " * design/art and run design/art/build_art.py again.",
        " */",
        "object PatulodArt {",
    ]
    for file, (name, doc) in ART.items():
        root = ET.parse(HERE / file).getroot()
        _, _, w, h = root.attrib["viewBox"].split()
        out.append(f"    /** {doc} */")
        out.append(f"    val {name}: ImageVector by lazy {{")
        out.append(f"        art(\"{name}\", {num(w)}, {num(h)}) {{")
        out += walk(root, "            ")
        out.append("        }")
        out.append("    }")
        out.append("")
    out[-1] = "}"
    out += [
        "",
        "private class ArtScope(private val builder: ImageVector.Builder) {",
        "    fun fill(color: Long, pathData: String, alpha: Float = 1f) {",
        "        builder.addPath(pathData = addPathNodes(pathData), fill = SolidColor(Color(color)), fillAlpha = alpha)",
        "    }",
        "",
        "    fun stroke(color: Long, width: Float, pathData: String, alpha: Float = 1f) {",
        "        builder.addPath(",
        "            pathData = addPathNodes(pathData),",
        "            stroke = SolidColor(Color(color)),",
        "            strokeAlpha = alpha,",
        "            strokeLineWidth = width,",
        "            strokeLineCap = StrokeCap.Round,",
        "            strokeLineJoin = StrokeJoin.Round,",
        "        )",
        "    }",
        "",
        "    fun rotated(degrees: Float, pivotX: Float, pivotY: Float, content: ArtScope.() -> Unit) {",
        "        builder.addGroup(rotate = degrees, pivotX = pivotX, pivotY = pivotY)",
        "        content()",
        "        builder.clearGroup()",
        "    }",
        "}",
        "",
        "private fun art(name: String, width: Float, height: Float, content: ArtScope.() -> Unit): ImageVector {",
        "    val builder = ImageVector.Builder(",
        "        name = \"PatulodArt.$name\",",
        "        defaultWidth = width.dp,",
        "        defaultHeight = height.dp,",
        "        viewportWidth = width,",
        "        viewportHeight = height,",
        "    )",
        "    ArtScope(builder).content()",
        "    return builder.build()",
        "}",
        "",
    ]
    with open(KOTLIN, "w", encoding="utf-8", newline="\n") as kotlin:
        kotlin.write("\n".join(out))
    print(f"Wrote {KOTLIN.relative_to(ROOT)} ({len(ART)} drawings)")


if __name__ == "__main__":
    main()
