#!/usr/bin/env python3
import argparse
import hashlib
import json
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

REPOSITORY = Path(__file__).resolve().parent.parent
THIRDPARTY = REPOSITORY.parent / "thirdparty"
DEFAULT_JAVA = Path("/usr/lib/jvm/java-25-openjdk-amd64/bin/java")
DEFAULT_BML = THIRDPARTY / "bml-0.36.0-dev.17-linux"
DEFAULT_PATCHBAY_SOURCE = THIRDPARTY / "patchbay-src"
FIXED_ZIP_TIME = (1980, 1, 1, 0, 0, 0)
FIXED_JAR_TIME = "1980-01-01T00:00:02Z"  # jar --date accepts nothing earlier


def run(command: list[str], capture: bool = False) -> str:
    print("+", " ".join(command), flush=True)
    result = subprocess.run(command, text=True, stdout=subprocess.PIPE if capture else None)
    if result.returncode != 0:
        raise SystemExit(f"BUILD_FAILED: {Path(command[0]).name} exited with {result.returncode}")
    return result.stdout if capture else ""


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


# The manifest's ID for a hooks.json target: an identical object's ID, else one derived from its names
def target_id(target: dict, targets: dict) -> str:
    for existing_id, existing in targets.items():
        if existing == target:
            return existing_id
    base = target["class"] if target["kind"] == "class" else f"{target['owner']}.{target['name']}"
    base = re.sub(r"[^A-Za-z0-9_.-]", "", base.replace("/", ".").replace("$", "_"))
    candidate, suffix = base, 2
    while candidate in targets:
        candidate, suffix = f"{base}-{suffix}", suffix + 1
    targets[candidate] = target
    return candidate


# The finished manifest: the source manifest plus the helper, targets, hooks and opens the mod kit found
def finished_manifest(source: dict, hooks_json: dict) -> dict:
    if hooks_json.get("fields"):
        raise SystemExit("added fields are not supported by this build script yet")
    targets = dict(source.get("targets", {}))
    hooks = list(source.get("hooks", []))

    # Each kit hook becomes a manifest hook naming its targets by ID, in BML's key order
    for kit_hook in hooks_json["hooks"]:
        hook = {"id": kit_hook["id"], "target": target_id(kit_hook["target"], targets),
                "transform": kit_hook["transform"]}
        if "returns" in kit_hook:
            hook["returns"] = kit_hook["returns"]
        if "method_from" in kit_hook:
            hook["method"] = {"from_target": target_id(kit_hook["method_from"], targets)}
            hook["body"] = {"template": kit_hook["body"]}
        if "match" in kit_hook:
            match = kit_hook["match"]
            hook["match"] = {"opcode": match["opcode"]}
            if "target" in match:
                hook["match"]["target"] = target_id(match["target"], targets)
            else:
                hook["match"].update({key: match[key] for key in ("owner", "name", "descriptor")})
            hook["match"]["occurrence"] = match["occurrence"]
        hook["bridge"] = kit_hook["bridge"]
        hooks.append(hook)

    # Helper class, non-public members to open, then everything else from the source manifest
    finished = {key: source[key] for key in ("manifest_version", "mod", "built_against")}
    if hooks_json["hook_classes"]:
        finished["helper"] = {"jar": "helper.jar", "class": hooks_json["hook_classes"][0]}
    opens = sorted({target_id(entry, targets) for entry in hooks_json["access"]})
    finished.update({"targets": targets, "hooks": hooks})
    if opens:
        finished["opens"] = opens
    finished.update({key: value for key, value in source.items() if key not in finished})
    return finished


def main() -> None:
    parser = argparse.ArgumentParser(description="Build a Patchbay mod from its source folder")
    parser.add_argument("mod_id", help="the mod's ID, which names its source folder in this repository")
    parser.add_argument("--bitwig-jars", type=Path,
                        help="a folder holding bitwig.jar and libs.jar of the build in built_against")
    parser.add_argument("--java", type=Path, default=DEFAULT_JAVA)
    parser.add_argument("--bml", type=Path, default=DEFAULT_BML, help="a BML release folder holding modkit/")
    parser.add_argument("--patchbay-source", type=Path, default=DEFAULT_PATCHBAY_SOURCE)
    parser.add_argument("--replace", action="store_true", help="overwrite an existing release ZIP")
    arguments = parser.parse_args()
    java = str(arguments.java)

    # Read the mod and find the Bitwig jars of the build it is written against
    mod_folder = REPOSITORY / arguments.mod_id
    source = json.loads((mod_folder / "mod.json").read_text("utf-8"))
    build_settings = json.loads((mod_folder / "build.json").read_text("utf-8"))
    mod_id, version = source["mod"]["id"], source["mod"]["version"]
    if mod_folder.name != mod_id:
        raise SystemExit(f"the source folder must be named {mod_id}, its mod ID")
    if (mod_folder / "images").exists():
        raise SystemExit("README images are not supported by this build script yet")
    built_against = source["built_against"]
    build_key = f"{built_against['platform']}-{built_against['bitwig_version']}"
    bitwig_jars = arguments.bitwig_jars or THIRDPARTY / f"bitwig-{build_key}"
    bitwig_jar, libs_jar = bitwig_jars / "bitwig.jar", bitwig_jars / "libs.jar"
    kit = arguments.bml / "modkit"

    # Each framework the code compiles against is its helper jar in the BML release, at exactly the named version
    framework_jars = []
    for entry in build_settings.get("classpath_mods", []):
        framework_id, _, framework_version = entry.partition("@")
        framework_folder = arguments.bml / "mods" / framework_id
        shipped_version = json.loads((framework_folder / "mod.json").read_text("utf-8"))["mod"]["version"]
        if shipped_version != framework_version:
            raise SystemExit(f"build.json asks for {entry}, {arguments.bml} has {shipped_version}")
        framework_jars.append(str(framework_folder / "helper.jar"))

    # Start clean, keeping the compile jar, which depends only on Bitwig's jar; releases sit in the mod's folder
    build_root = REPOSITORY / "build"
    work, out = build_root / mod_id / "work", build_root / mod_id / "out" / mod_id
    release = mod_folder / "releases" / f"{mod_id}-{version}.zip"
    if release.exists() and not arguments.replace:
        raise SystemExit(f"{release} exists; bump mod.version or pass --replace")
    shutil.rmtree(build_root / mod_id, ignore_errors=True)
    (work / "classes").mkdir(parents=True)
    out.mkdir(parents=True)
    compile_jar = build_root / f"compile-{build_key}.jar"
    if not compile_jar.exists():
        run([java, "-jar", str(kit / "bml-modkit.jar"), "compile-jar", str(bitwig_jar), str(compile_jar)])

    # Compile, then let the mod kit check the hooks against Bitwig's jar and restore Bitwig's names
    sources = sorted(str(path) for path in (mod_folder / "src").rglob("*.java"))
    classpath = ":".join([str(compile_jar), str(libs_jar), str(kit / "bml-api.jar"), *framework_jars])
    run([java, "-m", "jdk.compiler/com.sun.tools.javac.Main", "--release", str(build_settings["release"]),
         "-proc:none", "-encoding", "UTF-8", "-implicit:none", "-sourcepath", str(mod_folder / "src"),
         "-cp", classpath, "-d", str(work / "classes"), *sources])
    run([java, "-jar", str(kit / "bml-modkit.jar"), "finish", str(work / "classes"), str(work / "hooks.json"),
         str(bitwig_jar), str(libs_jar), *framework_jars])

    # Package the helper jar with any non-Java files from src/
    for resource in (mod_folder / "src").rglob("*"):
        if resource.is_file() and resource.suffix != ".java":
            destination = work / "classes" / resource.relative_to(mod_folder / "src")
            destination.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(resource, destination)
    run([java, "-m", "jdk.jartool/sun.tools.jar.Main", "--create", "--file", str(out / "helper.jar"),
         "--date", FIXED_JAR_TIME, "-C", str(work / "classes"), "."])

    # Write the installable folder: manifest, Bitwig dependencies, README, package files and their checksums
    hooks_json = json.loads((work / "hooks.json").read_text("utf-8"))
    (out / "mod.json").write_text(json.dumps(finished_manifest(source, hooks_json), indent=2) + "\n", "utf-8")
    uses = run([sys.executable, "-I", str(arguments.patchbay_source / "tools/mod_uses.py"), "list",
                str(out / "helper.jar"), str(bitwig_jar)], capture=True)
    (out / "uses.tsv").write_text(uses.rstrip("\n") + "\n", "utf-8")
    shutil.copy2(mod_folder / "README.md", out / "README.md")
    if (mod_folder / "package").is_dir():
        shutil.copytree(mod_folder / "package", out, dirs_exist_ok=True)
    shipped = sorted(path for path in out.rglob("*") if path.is_file())
    sums = "".join(f"{sha256(path.read_bytes())}  {path.relative_to(out).as_posix()}\n" for path in shipped)
    (out / "SHA256SUMS.txt").write_text(sums, "utf-8")

    # Zip the release with the mod folder at the top, adding the source so anyone can rebuild it
    release.parent.mkdir(parents=True, exist_ok=True)
    entries = {path.relative_to(out).as_posix(): path for path in out.rglob("*") if path.is_file()}
    entries["build.json"] = mod_folder / "build.json"
    entries.update({"src/" + path.relative_to(mod_folder / "src").as_posix(): path
                    for path in (mod_folder / "src").rglob("*") if path.is_file()})
    with zipfile.ZipFile(release, "w") as archive:
        for name, path in sorted(entries.items()):
            entry = zipfile.ZipInfo(f"{mod_id}/{name}", FIXED_ZIP_TIME)
            entry.compress_type = zipfile.ZIP_DEFLATED
            archive.writestr(entry, path.read_bytes())
    print(f"BUILD_OK {mod_id} {version} folder={out} release={release}", flush=True)


if __name__ == "__main__":
    main()
