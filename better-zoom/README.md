# Interface: Better Zoom

## Overview

In vanilla Bitwig, the user has to manually set the sizes of arranger lanes and mixer strips through either drag-and-drop or keyboard shortcuts.
This mod implements an alternative perspective - these sizes should be controlled with the mouse wheel or trackpad, the same way as zooming in and out of the arranger timeline.

## Changes

This mod makes four key changes under the hood:

- **Wheel/trackpad control.** Mouse wheel can now control the sizes of arranger lanes and mixer strips; my `scroll-actions` mod extends this to trackpads.
- **Shared lane/strip sizes.** In order to make wheel/trackpad based zoom controls feel more intuitive, zooming sets all lanes/strips to the same size.
- **Stuff under the pointer doesn't move.** Zooming with your pointer over a lane/strip keeps it under your pointer.
- **Smooth, high-resolution input.** Trackpads and high-resolution wheels zoom continuously and smoothly.

## Controls

With vanilla Bitwig controls:

- `Ctrl + Scroll` to resize arranger lanes
- `Ctrl + Alt + Scroll` to resize mixer strips.

It is strongly recommended that you use this mod with my `scroll-actions` mod, which gives you control over these combinations.

## Requirements

Bitwig Studio 6.1.1 or newer: on older versions, Patchbay shows the mod as not available.
Trackpad control requires my `scroll-actions` mod to also be installed; it is otherwise optional.
Please note that this mod has not been tested extensively on trackpads; feedback is welcome.
