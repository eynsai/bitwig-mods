# bitwig-mods

My mods for Bitwig Studio, loaded by [Patchbay](https://github.com/shaboogen-dev/Patchbay).

| Mod | What it does |
|---|---|
| [Interface: Scroll Actions](scroll-actions/README.md) | Choose what the wheel, trackpad scrolling and pinch do with each combination of Shift, Ctrl and Alt. |
| [Interface: Better Zoom](better-zoom/README.md) | Scroll to zoom arranger lane and mixer strip sizes, keeping content under the pointer in place. |
| [Interface: Automation Axis Snapping](automation-axis-snapping/README.md) | Dragging an automation point moves it only in time or only in value. |
| [Interface: Linux Drag Release Fix](linux-drag-release-fix/README.md) | On Linux, the pointer reappears where a drag ended instead of where it started. |

## Installing

With [Patchbay Launcher](https://github.com/arius77R/patchbay-launcher), add `eynsai/bitwig-mods` under Sources, then pick the mods in the Mods tab.

Without it, download the mods' ZIPs from [Releases](https://github.com/eynsai/bitwig-mods/releases).
In Patchbay, use **Mods → Add Mod…**, pick the ZIPs, enable the mods and click **Load**.
Scroll Actions and Automation Axis Snapping also need **Framework: Settings**, which ships with Patchbay.

## Building

Each mod's folder is its source, in Patchbay's source layout (`docs/sdk/mods.md` in Patchbay), and is written against Bitwig 6.1.4's Linux names.

You need:

- a JDK 25 with `ct.sym`, which `javac --release` needs (on Ubuntu, `openjdk-25-jdk-headless`, not only the JRE), and Python 3;
- Bitwig 6.1.4's `bitwig.jar` and `libs.jar` from its Linux package (unpack the `.deb` with `dpkg-deb -x`, which installs nothing);
- Patchbay's Linux release, its source, and its map packs (the `workspace-maps` release asset).

`tools/build.py` looks for them in a `thirdparty/` folder beside this repository, as `bitwig-linux-6.1.4/`, `bml-<version>-linux/`, `patchbay-src/` and `bml-maps-<version>/`.
`--bitwig-jars`, `--bml`, `--patchbay-source` and `--java` point it elsewhere.

```
python3 -I tools/build.py <mod-id>
```

The build checks every hook against Bitwig's jar, writes the installable folder to `build/<mod-id>/out/<mod-id>/` and the release to `<mod-id>/releases/<mod-id>-<version>.zip`.
A release ZIP is never overwritten: bump `mod.version`, or pass `--replace`.

### Checking

Which Bitwig builds a mod's names translate to, per map pack:

```
python3 -I ../thirdparty/patchbay-src/tools/mod_uses.py check build/<mod-id>/out/<mod-id>/uses.tsv <map pack zip> linux-6.1.4
```

The offline check runs Patchbay's preparation of Bitwig without starting it, and ends with `PREPARE_OK` on success.
It needs a folder holding the mod's installable folder and those of the frameworks it uses, and a Bitwig root of the version to check.
A root built by hand needs `bin/bitwig.jar`, `bin/libs.jar`, `lib/jre` (a link to the JDK works) and `resources/`.

```
BML_JAVA=<jdk>/bin/java sh ../thirdparty/bml-<version>-linux/loader/prepare-mod.sh <bitwig root>/bin <mods folder>
```

It writes the prepared runtime into that Patchbay release's `loader/mod-runtime/`.
