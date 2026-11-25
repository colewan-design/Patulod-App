"""
reference_underlay.py - create the Walkthrough scene and lay the reference floor plans
under each floor at true scale (12 m x 10 m), as a CAD-style underlay for checking walls.

Viewport only: the "Reference" collection is excluded from renders and exports.
"""

import common


def main(live: bool = False) -> dict:
    cfg = common.load_config("building.json")
    scene = common.ensure_scene(live=live)
    fp = cfg["footprint"]
    levels = {k: v["floor_z"] for k, v in cfg["levels"].items()}
    objs = common.add_reference_underlays(scene, fp["width_x"], fp["depth_y"], levels)
    if len(objs) > 1:
        objs[1].hide_viewport = False
        objs[1].hide_set(True) if live else None
    if live:
        common.frame_viewport(target=(6.0, 5.0, 0.0), distance=24.0, pitch_deg=35.0, yaw_deg=-20.0)
        common.redraw(live)
    return {"scene": scene.name, "underlays": [o.name for o in objs]}


if __name__ == "__main__":
    main()
