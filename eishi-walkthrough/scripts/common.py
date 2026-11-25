"""
common.py - shared helpers for the Eishi walkthrough pipeline (runs inside Blender).

Everything here is plain `bpy` / `bmesh` data-API code (no operators), so it works
both in a live Blender session (via MCP, see mcp_exec.py) and headless
(`blender -b --python build_scene.py`).
"""

from __future__ import annotations

import json
import math
import os

import bpy
import bmesh

SCRIPTS_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT_DIR = os.path.dirname(SCRIPTS_DIR)
CONFIG_DIR = os.path.join(PROJECT_DIR, "config")
ASSETS_DIR = os.path.join(PROJECT_DIR, "assets")
OUTPUT_DIR = os.path.join(PROJECT_DIR, "output")

SCENE_NAME = "Walkthrough"
REFERENCE_IMAGE = os.path.join(ASSETS_DIR, "reference", "walkthrough_test_building_reference.png")


# --------------------------------------------------------------------------- config

def load_config(name: str) -> dict:
    with open(os.path.join(CONFIG_DIR, name), encoding="utf-8") as fh:
        return json.load(fh)


def out_path(*parts: str) -> str:
    path = os.path.join(OUTPUT_DIR, *parts)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    return path


# --------------------------------------------------------------------------- scene

def ensure_scene(live: bool = False) -> bpy.types.Scene:
    """Get/create the walkthrough scene, set metric units and (live) show it in the window."""
    scene = bpy.data.scenes.get(SCENE_NAME)
    if scene is None:
        scene = bpy.data.scenes.new(SCENE_NAME)
    us = scene.unit_settings
    us.system = "METRIC"
    us.length_unit = "METERS"
    us.scale_length = 1.0
    if live:
        for window in bpy.context.window_manager.windows:
            if window.scene != scene:
                window.scene = scene
    return scene


def get_collection(name: str, parent: bpy.types.Collection | None = None,
                   scene: bpy.types.Scene | None = None) -> bpy.types.Collection:
    scene = scene or bpy.data.scenes[SCENE_NAME]
    parent = parent or scene.collection
    coll = bpy.data.collections.get(name)
    if coll is None:
        coll = bpy.data.collections.new(name)
    if coll.name not in parent.children:
        parent.children.link(coll)
    return coll


def clear_collection(coll: bpy.types.Collection) -> None:
    """Delete all objects in a collection tree (and the orphaned mesh data)."""
    for child in list(coll.children):
        clear_collection(child)
        bpy.data.collections.remove(child)
    for obj in list(coll.objects):
        data = obj.data
        bpy.data.objects.remove(obj, do_unlink=True)
        if data is not None and getattr(data, "users", 1) == 0:
            if isinstance(data, bpy.types.Mesh):
                bpy.data.meshes.remove(data)
            elif isinstance(data, bpy.types.Curve):
                bpy.data.curves.remove(data)
            elif isinstance(data, bpy.types.Light):
                bpy.data.lights.remove(data)
            elif isinstance(data, bpy.types.Camera):
                bpy.data.cameras.remove(data)


def get_material(key: str) -> bpy.types.Material:
    """Materials are created empty here and configured by setup_materials.py (by name)."""
    name = "M_" + key
    mat = bpy.data.materials.get(name)
    if mat is None:
        mat = bpy.data.materials.new(name)
        mat["material_key"] = key
    return mat


def redraw(live: bool) -> None:
    """Force the viewport to refresh so a live viewer sees progress between stages."""
    if not live:
        return
    try:
        for window in bpy.context.window_manager.windows:
            for area in window.screen.areas:
                area.tag_redraw()
        bpy.ops.wm.redraw_timer(type="DRAW_WIN_SWAP", iterations=1)
    except Exception:
        pass


def frame_viewport(target=(6.0, 5.0, 2.0), distance=32.0, pitch_deg=62.0, yaw_deg=-32.0,
                   shading: str = "MATERIAL") -> None:
    """Point every 3D viewport at the building (live sessions only)."""
    from mathutils import Euler, Vector
    rot = Euler((math.radians(pitch_deg), 0.0, math.radians(yaw_deg))).to_quaternion()
    for window in bpy.context.window_manager.windows:
        for area in window.screen.areas:
            if area.type != "VIEW_3D":
                continue
            space = area.spaces.active
            space.shading.type = shading
            space.clip_end = 1000.0
            r3d = space.region_3d
            r3d.view_perspective = "PERSP"
            r3d.view_location = Vector(target)
            r3d.view_rotation = rot
            r3d.view_distance = distance


# --------------------------------------------------------------------------- reference underlay

# Pixel boxes of the two plans inside the reference sheet (measured on the 1536 x 1024 image).
# (left, top, right, bottom) of the 12 m x 10 m outer wall line.
PLAN_PIXEL_BOXES = {
    "GF": (390.0, 103.0, 888.0, 510.0),
    "SF": (990.0, 103.0, 1510.0, 510.0),
}
REF_IMAGE_SIZE = (1536.0, 1024.0)


def add_reference_underlays(scene: bpy.types.Scene, width: float, depth: float,
                            levels: dict[str, float]) -> list[bpy.types.Object]:
    """Lay each floor plan from the reference sheet under its floor at true scale (viewport only)."""
    if not os.path.exists(REFERENCE_IMAGE):
        return []
    coll = get_collection("Reference", scene=scene)
    clear_collection(coll)
    img = bpy.data.images.load(REFERENCE_IMAGE, check_existing=True)
    w_img, h_img = (img.size[0] or REF_IMAGE_SIZE[0]), (img.size[1] or REF_IMAGE_SIZE[1])
    sx, sy = w_img / REF_IMAGE_SIZE[0], h_img / REF_IMAGE_SIZE[1]

    mat = bpy.data.materials.get("M_reference_plan") or bpy.data.materials.new("M_reference_plan")
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    emit = nt.nodes.new("ShaderNodeEmission")
    tex = nt.nodes.new("ShaderNodeTexImage")
    tex.image = img
    nt.links.new(tex.outputs["Color"], emit.inputs["Color"])
    nt.links.new(emit.outputs["Emission"], out.inputs["Surface"])

    objs = []
    for level, z in levels.items():
        left, top, right, bottom = PLAN_PIXEL_BOXES[level]
        u0, u1 = left * sx / w_img, right * sx / w_img
        v0, v1 = 1.0 - bottom * sy / h_img, 1.0 - top * sy / h_img
        me = bpy.data.meshes.new(f"REF_{level}_Plan")
        me.from_pydata([(0, 0, 0), (width, 0, 0), (width, depth, 0), (0, depth, 0)], [], [(0, 1, 2, 3)])
        uv = me.uv_layers.new(name="UVMap")
        for loop, (u, v) in zip(uv.data, [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]):
            loop.uv = (u, v)
        me.materials.append(mat)
        obj = bpy.data.objects.new(f"REF_{level}_Plan", me)
        obj.location = (0.0, 0.0, z + 0.012)
        obj.hide_render = True
        obj["category"] = "reference"
        coll.objects.link(obj)
        objs.append(obj)
    coll.hide_render = True
    return objs
