# Interface: Automation Axis Snapping

## Overview

In vanilla Bitwig, dragging an automation point moves it in time and value at once, so a small wobble of the mouse shifts it along the axis you meant to keep.
This mod locks each drag to one axis, so the point moves only in time or only in value.

## Changes

- **Picks the axis for you.** The point stays put until the drag has clearly moved more in one direction than the other, then follows that axis.
- **Ignores wobble.** Small sideways movement during a locked drag never moves the point off its axis.
- **Lets you break free.** A large, deliberate move off the axis releases the lock for the rest of that drag.

This applies to moving points and dragging segments, in the arranger and the detail editor.
Dragging out a new point is never snapped.

## Settings

| Setting | Description |
|---|---|
| Enable axis snapping when dragging automation | Turns the mod on or off. |
| Axis decision threshold | How far to drag before the axis is chosen. |
| Unsnapping threshold | How far to drag off the axis to release the lock. |

## Requirements

Bitwig Studio 6.0 or newer.
The settings need Framework: Settings, which Patchbay ticks along with this mod.
On Linux, my `linux-drag-release-fix` mod is recommended, so that the pointer reappears on the moved point after a drag.
