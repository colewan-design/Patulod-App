"""
Turns the Komyuter icon sheets (sheet-a.png, sheet-b.png: black line icons on
transparent, each named underneath) into the vector icons both Android apps
use. Re-run it whenever a sheet or the choice of sheet below changes; never
edit the generated Kotlin or SVG by hand.

    pip install numpy pillow opencv-python potracer
    python design/icons/build_icons.py                  # from the repo root
    python design/icons/build_icons.py --preview out/   # also write a check render

Writes:
    android/core/designsystem/src/main/java/com/patulod/core/designsystem/PatulodIcons.kt
    design/icons/svg/<name>.svg      the same icons for the web, filled with currentColor

Both sheets hold the same 46 icons in the same order, drawn twice; ICONS says
which drawing each icon takes. Every icon is scaled by the same factor, so the
stroke weight stays even across the set, and centred on a 24-unit grid. Only
icons too big for the grid at that scale are shrunk to fit.
"""

import argparse
from pathlib import Path

import cv2
import numpy as np
import potrace
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
HERE = ROOT / "design/icons"
KOTLIN = ROOT / "android/core/designsystem/src/main/java/com/patulod/core/designsystem/PatulodIcons.kt"

# The order the icons are drawn in on both sheets, left to right, top to bottom.
SHEET_ORDER = """
back forward chevron_right menu close add check send slide open
cat_parcel cat_pabili cat_food cat_queueing cat_custom cat_ride pin store passenger_pickup navigate
saved_places post_errand history offers messages chat call notifications report profile
rider_profile my_errands service_settings safety blocked star_filled star_outline helmet camera add_photo
image delete license orcr selfie calendar
""".split()

# name: (Kotlin name, sheet, mirrored in right-to-left layouts, what it is for)
ICONS = {
    "back": ("Back", "b", True, "Go to the previous screen."),
    "forward": ("Forward", "b", True, "Continue to the next step."),
    "chevron_right": ("ChevronRight", "b", True, "A row that opens another screen."),
    "menu": ("Menu", "b", False, "Open the side menu."),
    "close": ("Close", "b", False, "Close a screen or remove a photo."),
    "add": ("Add", "b", False, "Start a new errand."),
    "check": ("Check", "b", False, "A finished step."),
    "send": ("Send", "b", True, "Send a chat message."),
    # Sheet b draws the whole slide control; the thumb only wants the arrow.
    "slide": ("Slide", "a", True, "The thumb of a slide-to-confirm control."),
    "open": ("Open", "b", False, "Open an errand's details."),
    "cat_parcel": ("Parcel", "b", False, "Errand category: deliver a parcel or documents."),
    "cat_pabili": ("Pabili", "b", False, "Errand category: buy groceries or items for the customer."),
    "cat_food": ("Food", "b", False, "Errand category: pick up food from a restaurant."),
    "cat_queueing": ("Queueing", "b", False, "Errand category: wait in line for the customer."),
    "cat_custom": ("Custom", "b", False, "Errand category: anything else the customer describes."),
    "cat_ride": ("Ride", "b", False, "A motorcycle ride; also the rider on the map and the progress bar."),
    "pin": ("Pin", "b", False, "A location or drop-off point."),
    "store": ("Store", "b", False, "A pickup at a shop or business."),
    "passenger_pickup": ("PassengerPickup", "b", False, "Where to pick up a passenger."),
    "navigate": ("Navigate", "b", False, "Open directions in a maps app."),
    "saved_places": ("SavedPlaces", "b", False, "The customer's saved addresses."),
    "post_errand": ("PostErrand", "b", False, "Post a new errand."),
    "history": ("History", "b", False, "Past errands."),
    "offers": ("Offers", "b", False, "The rider's price offers on errands."),
    "messages": ("Messages", "b", False, "The rider's conversations."),
    "chat": ("Chat", "b", False, "Message the rider or customer."),
    "call": ("Call", "b", False, "Phone the rider, the customer or emergency services."),
    # Sheet b's bell rings; at 24 dp the plain bell reads better.
    "notifications": ("Notifications", "a", False, "Alerts and updates."),
    "report": ("Report", "b", False, "Report or block someone."),
    "profile": ("Profile", "b", False, "The user's account and details."),
    "rider_profile": ("RiderProfile", "b", False, "The rider's ratings, reviews and earnings."),
    "my_errands": ("MyErrands", "b", False, "The list of errands, current and past."),
    "service_settings": ("ServiceSettings", "b", False, "The areas and errand types a rider takes."),
    "safety": ("Safety", "b", False, "Safety tips and the emergency number."),
    "blocked": ("Blocked", "b", False, "People the user has blocked."),
    "star_filled": ("StarFilled", "b", False, "A chosen star in a rating."),
    "star_outline": ("StarOutline", "b", False, "A star not chosen in a rating."),
    "helmet": ("Helmet", "b", False, "Wear the helmet the rider hands you."),
    "camera": ("Camera", "b", False, "Change the profile photo."),
    "add_photo": ("AddPhoto", "b", False, "Attach photos to an errand."),
    "image": ("Image", "b", False, "An empty photo slot."),
    "delete": ("Delete", "b", False, "Remove a saved place."),
    "license": ("License", "b", False, "Driver's licence upload."),
    "orcr": ("OrCr", "b", False, "Vehicle registration (OR/CR) upload."),
    "selfie": ("Selfie", "b", False, "Selfie upload for identity checks."),
    "calendar": ("Calendar", "b", False, "Pick a date."),
}

# A filled star is the outline star with its middle filled in, so the two line
# up exactly when a rating swaps one for the other.
FILLED_FROM = {"star_filled": "star_outline"}

GRID = 24.0
# A typical icon's longer side, in sheet pixels, becomes this many grid units.
TYPICAL_SIZE = 20.0
# No icon grows past this, so at least one unit of the grid stays clear all round.
MAX_SIZE = 22.0
# Ink smaller than this many sheet pixels is a speck, not drawing.
MIN_AREA = 20
# Each icon is traced at this multiple of its sheet size, from the smoothed edge.
UPSCALE = 4

GENERATED = "Generated by design/icons/build_icons.py from design/icons/sheet-*.png. Do not edit by hand."


# ---- finding the icons on a sheet ----------------------------------------------

def runs(profile: np.ndarray, min_gap: int) -> list:
    """Spans of non-zero entries, joining spans less than min_gap apart."""
    out = []
    on = profile > 0
    i, n = 0, len(on)
    while i < n:
        if not on[i]:
            i += 1
            continue
        j = i
        while j < n and on[j]:
            j += 1
        if out and i - out[-1][1] < min_gap:
            out[-1][1] = j
        else:
            out.append([i, j])
        i = j
    return out


def find_icons(alpha: np.ndarray) -> list:
    """The icons' boxes (x0, y0, x1, y1) in sheet order, labels left out."""
    ink = alpha >= 128
    rows = []
    for y0, y1 in runs(ink.sum(1), 4):
        if rows and y1 - y0 < 35:  # a row of labels belongs to the icons above it
            rows[-1][1] = y1
        else:
            rows.append([y0, y1])
    boxes = []
    for y0, y1 in rows:
        for x0, x1 in runs(ink[y0:y1].sum(0), 14):
            cell = ink[y0:y1, x0:x1]
            profile = cell.sum(1)
            spans = runs(profile, 4)
            label = spans[-1]
            if len(spans) > 1 and label[1] - label[0] <= 36:
                split = label[0]
            else:  # the label touches the icon: cut at the thinnest row above it
                lo, hi = label[1] - 40, label[1] - 18
                split = lo + int(np.argmin(profile[lo:hi]))
            ys, xs = np.nonzero(cell[:split])
            boxes.append((x0 + xs.min(), y0 + ys.min(), x0 + xs.max() + 1, y0 + ys.max() + 1))
    return boxes


def drop_small(mask: np.ndarray, min_area: int) -> np.ndarray:
    count, labels, stats, _ = cv2.connectedComponentsWithStats(mask.astype(np.uint8), connectivity=8)
    keep = stats[:, cv2.CC_STAT_AREA] >= min_area
    keep[0] = False
    return keep[labels]


def fill_holes(mask: np.ndarray) -> np.ndarray:
    padded = np.pad(mask, 1).astype(np.uint8)
    flood = padded.copy()
    cv2.floodFill(flood, None, (0, 0), 1)
    holes = flood == 0
    return (padded.astype(bool) | holes)[1:-1, 1:-1]


# ---- tracing -------------------------------------------------------------------

def icon_mask(alpha: np.ndarray, box) -> np.ndarray:
    """The icon's ink, cut from the sheet with a margin."""
    x0, y0, x1, y1 = box
    # One pixel past the box keeps the soft edge but not the label just below it.
    crop = np.pad(alpha[y0 - 1:y1 + 1, x0 - 1:x1 + 1], 3)
    ink = drop_small(crop >= 128, MIN_AREA)
    # Only keep alpha where the ink survived, so a dropped speck stays dropped.
    keep = cv2.dilate(ink.astype(np.uint8), np.ones((5, 5), np.uint8)).astype(bool)
    return np.where(keep, crop, 0).astype(np.float32) / 255.0


def smooth_mask(coverage: np.ndarray) -> np.ndarray:
    """Upscale the anti-aliased coverage and cut it at half, for a smooth edge."""
    big = cv2.resize(coverage, None, fx=UPSCALE, fy=UPSCALE, interpolation=cv2.INTER_CUBIC)
    big = cv2.GaussianBlur(big, (0, 0), UPSCALE * 0.35)
    return big >= 0.5


def trace(mask: np.ndarray):
    # potrace traces the dark pixels of an image; Bitmap inverts boolean input.
    return potrace.Bitmap(~mask).trace(
        turdsize=MIN_AREA * UPSCALE * UPSCALE, alphamax=1.0, opticurve=True, opttolerance=0.2 * UPSCALE,
    )


def path_data(curves, transform) -> str:
    def pt(p):
        x, y = transform(p.x, p.y)
        return f"{_num(x)},{_num(y)}"

    out = []
    for curve in curves:
        out.append(f"M{pt(curve.start_point)}")
        for seg in curve.segments:
            if seg.is_corner:
                out.append(f"L{pt(seg.c)}L{pt(seg.end_point)}")
            else:
                out.append(f"C{pt(seg.c1)} {pt(seg.c2)} {pt(seg.end_point)}")
        out.append("Z")
    return "".join(out)


def _num(v: float) -> str:
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s in ("", "-0") else s


# ---- output --------------------------------------------------------------------

def kotlin(icons: list) -> str:
    entries = []
    for name, data in icons:
        kt, _, mirror, doc = ICONS[name]
        mirror_arg = ", autoMirror = true" if mirror else ""
        entries.append(
            f"    /** {doc} */\n"
            f"    val {kt}: ImageVector by lazy {{\n"
            f"        icon(\"{kt}\", \"{data}\"{mirror_arg})\n"
            f"    }}\n"
        )
    body = "\n".join(entries)
    return f"""// {GENERATED}
package com.patulod.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The Komyuter icon set: one-colour line icons on a 24-unit grid, traced from
 * the sheets in design/icons. `Icon` tints them, like the Material icons they
 * replace. To change one, change the sheet or design/icons/build_icons.py and
 * run the script again.
 */
object PatulodIcons {{
{body}}}

private fun icon(name: String, pathData: String, autoMirror: Boolean = false): ImageVector =
    ImageVector.Builder(
        name = "PatulodIcons.$name",
        defaultWidth = {int(GRID)}.dp,
        defaultHeight = {int(GRID)}.dp,
        viewportWidth = {_num(GRID)}f,
        viewportHeight = {_num(GRID)}f,
        autoMirror = autoMirror,
    ).addPath(
        pathData = addPathNodes(pathData),
        pathFillType = PathFillType.EvenOdd,
        fill = SolidColor(Color.Black),
    ).build()
"""


def svg(data: str) -> str:
    g = _num(GRID)
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" width="{g}" height="{g}" viewBox="0 0 {g} {g}">'
        f'<path fill="currentColor" fill-rule="evenodd" d="{data}"/></svg>\n'
    )


def write(path: Path, text: str):
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--preview", type=Path, help="directory for a check render")
    args = parser.parse_args()

    assert set(ICONS) == set(SHEET_ORDER), set(ICONS) ^ set(SHEET_ORDER)
    sheets = {}
    for key in sorted({sheet for _, sheet, _, _ in ICONS.values()}):
        alpha = np.array(Image.open(HERE / f"sheet-{key}.png").convert("RGBA"))[..., 3]
        boxes = find_icons(alpha)
        assert len(boxes) == len(SHEET_ORDER), f"sheet-{key}.png: found {len(boxes)} icons, expected {len(SHEET_ORDER)}"
        sheets[key] = (alpha, dict(zip(SHEET_ORDER, boxes)))

    # One scale for every icon: the median icon's longer side becomes TYPICAL_SIZE.
    sizes = [max(b[2] - b[0], b[3] - b[1]) for _, boxes in sheets.values() for b in boxes.values()]
    scale = TYPICAL_SIZE / float(np.median(sizes))

    traced, out = {}, []
    for name in SHEET_ORDER:
        source = FILLED_FROM.get(name, name)
        alpha, boxes = sheets[ICONS[source][1]]
        mask = smooth_mask(icon_mask(alpha, boxes[source]))
        if name in FILLED_FROM:
            mask = fill_holes(mask)
        curves = trace(mask)

        ys, xs = np.nonzero(mask)
        w, h = (xs.max() + 1 - xs.min()) / UPSCALE, (ys.max() + 1 - ys.min()) / UPSCALE
        k = min(scale, MAX_SIZE / max(w, h)) / UPSCALE
        cx, cy = (xs.min() + xs.max() + 1) / 2, (ys.min() + ys.max() + 1) / 2
        c = GRID / 2
        data = path_data(curves, lambda x, y: (c + (x - cx) * k, c + (y - cy) * k))
        out.append((name, data))
        traced[name] = (curves, (cx, cy, k))
        write(HERE / f"svg/{name}.svg", svg(data))

    write(KOTLIN, kotlin(out))
    total = sum(len(d) for _, d in out)
    print(f"{len(out)} icons, {total:,} chars of path data, scale {scale:.4f} units per sheet pixel")
    print(f"wrote {KOTLIN.relative_to(ROOT)} and design/icons/svg/")
    if args.preview:
        preview(args.preview, traced)


# ---- check render (only with --preview) ------------------------------------------

def rasterize(curves, size: int, transform, steps=24) -> np.ndarray:
    """Even-odd fill of the traced curves at size x size pixels."""
    out = np.zeros((size, size), np.uint8)
    for curve in curves:
        cur = curve.start_point
        pts = [transform(cur.x, cur.y)]
        for seg in curve.segments:
            if seg.is_corner:
                pts += [transform(seg.c.x, seg.c.y), transform(seg.end_point.x, seg.end_point.y)]
            else:
                p0, p1, p2, p3 = cur, seg.c1, seg.c2, seg.end_point
                for t in np.linspace(0, 1, steps)[1:]:
                    u = 1 - t
                    x = u**3 * p0.x + 3 * u * u * t * p1.x + 3 * u * t * t * p2.x + t**3 * p3.x
                    y = u**3 * p0.y + 3 * u * u * t * p1.y + 3 * u * t * t * p2.y + t**3 * p3.y
                    pts.append(transform(x, y))
            cur = seg.end_point
        poly = np.zeros((size, size), np.uint8)
        cv2.fillPoly(poly, [np.round(np.array(pts) * 16).astype(np.int32)], 1, lineType=cv2.LINE_8, shift=4)
        out ^= poly
    return out


def render(curves, place, px: int) -> Image.Image:
    """The icon at px x px, anti-aliased by drawing it eight times bigger."""
    cx, cy, k = place
    ss = 8
    big = px * ss
    f = big / GRID
    m = rasterize(curves, big, lambda x, y: ((GRID / 2 + (x - cx) * k) * f, (GRID / 2 + (y - cy) * k) * f))
    return Image.fromarray(255 - m * 255).resize((px, px), Image.LANCZOS)


def preview(out_dir: Path, traced: dict):
    from PIL import ImageDraw

    out_dir.mkdir(parents=True, exist_ok=True)
    sizes = (16, 24, 48, 96)
    cell_w, cell_h, cols = sum(sizes) + 10 * len(sizes) + 10, 96 + 30, 4
    rows = -(-len(SHEET_ORDER) // cols)
    sheet = Image.new("L", (cell_w * cols, cell_h * rows), 255)
    draw = ImageDraw.Draw(sheet)
    for i, name in enumerate(SHEET_ORDER):
        x, y = (i % cols) * cell_w + 10, (i // cols) * cell_h + 4
        draw.text((x, y), name, fill=120)
        curves, place = traced[name]
        for px in sizes:
            img = render(curves, place, px)
            draw.rectangle([x - 1, y + 17, x + px, y + 18 + px], outline=225)
            sheet.paste(img, (x, y + 18))
            x += px + 10
    sheet.save(out_dir / "icons_preview.png")
    print(f"wrote {out_dir / 'icons_preview.png'}")


if __name__ == "__main__":
    main()
