# Interface: Linux Drag Release Fix

## Overview

In vanilla Bitwig on Linux, drags that hide the pointer, such as moving automation points or turning knobs, release it near where the drag started instead of where it ended.
This mod puts the pointer back where it belongs.

## Changes

- **The pointer reappears where the drag ended.** Bitwig moves the pointer there on release, but on Linux it mistakes that move for mouse motion and undoes it.
- **Curvature drags release on the curve.** After bending an automation curve in a lane, the pointer reappears on the curve, as it already does in the curve editor.

## Requirements

Bitwig Studio 6.0 or newer on Linux.

### Info for Wayland users

Under Wayland, Bitwig runs through Xwayland; an issue in Xwayland blocks this mod from fixing anything.
The fix there needs my [`xwayland-pointer-warp-patch`](https://github.com/eynsai/xwayland-pointer-warp-patch).
This requires GNOME 50 or newer.
