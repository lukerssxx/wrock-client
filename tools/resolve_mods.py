#!/usr/bin/env python3
"""Resolve the Wrock companion modpack against Modrinth and build the pack files.

For every mod in tools/modpack.json this asks the Modrinth API (v2) for the newest version
that supports the pack's Minecraft version and loader, then:

  * prints a resolution table, and every incompatibility it finds: mods with no build for the
    target version, required dependencies missing from the pack (they're added automatically),
    and declared incompatibilities between mods in the pack;
  * writes build/modpack/modrinth.index.json (Modrinth pack format 1, with sha1/sha512 hashes
    and file sizes straight from Modrinth);
  * writes build/modpack/wrock-pack.mrpack (the index, plus the built build/libs/wrock-client-*.jar
    under overrides/mods/ unless --no-wrock);
  * writes build/modpack/launcher_profile.json (a Minecraft Launcher profile entry for the
    Fabric version, with its own game directory);
  * writes build/modpack/CREDITS.md (every mod, its license and link).

Other mods are never copied into Wrock's jar; the pack only references their official
Modrinth downloads. Standard library only.

Usage:
  python3 tools/resolve_mods.py [--verify] [--no-wrock] [--game-dir DIR]
    --verify     download every file and check its sha512 against the index
    --no-wrock   don't bundle Wrock's own jar in the pack's overrides
    --game-dir   game directory for the launcher profile (default: ~/.minecraft/wrock)

Exit status: 0 if every required mod resolved and no incompatibility was found, else 1.
"""

import argparse
import hashlib
import json
import os
import sys
import urllib.parse
import urllib.request
import zipfile

API = "https://api.modrinth.com/v2"
USER_AGENT = "wrock-client-tools/1.0 (modpack resolver)"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def get(path, params=None):
    url = API + path
    if params:
        url += "?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.load(r)


def pick_version(versions):
    """Newest release if there is one, else the newest beta/alpha (Modrinth lists newest first)."""
    for v in versions:
        if v.get("version_type") == "release":
            return v
    return versions[0] if versions else None


def primary_file(version):
    files = version.get("files", [])
    for f in files:
        if f.get("primary"):
            return f
    return files[0] if files else None


class Resolver:
    def __init__(self, spec):
        self.spec = spec
        self.game = spec["minecraft"]
        self.loader = spec["loader"]
        self.projects = {}      # project id -> project json
        self.chosen = {}        # project id -> (entry, version)
        self.problems = []      # (severity, message)
        self.notes = []

    def project(self, slug_or_id):
        p = get("/project/" + urllib.parse.quote(slug_or_id))
        self.projects[p["id"]] = p
        return p

    def versions(self, project_id):
        return get("/project/%s/version" % project_id, {
            "loaders": json.dumps([self.loader]),
            "game_versions": json.dumps([self.game]),
        })

    def add(self, entry, auto=False):
        p = self.project(entry["slug"])
        if p["id"] in self.chosen:
            return
        v = pick_version(self.versions(p["id"]))
        if v is None:
            sev = "ERROR" if entry.get("required") else "SKIP"
            self.problems.append((sev, "%s: no %s build for Minecraft %s" % (p["title"], self.loader, self.game)))
            return
        if v.get("version_type") != "release":
            self.notes.append("%s: only a %s build exists for %s (%s)" % (p["title"], v["version_type"], self.game, v["version_number"]))
        self.chosen[p["id"]] = (dict(entry, auto=auto), v)

    def resolve_dependencies(self):
        changed = True
        while changed:
            changed = False
            for pid, (entry, v) in list(self.chosen.items()):
                for dep in v.get("dependencies", []):
                    dep_pid = dep.get("project_id")
                    if dep_pid is None and dep.get("version_id"):
                        dep_pid = get("/version/" + dep["version_id"])["project_id"]
                    if dep_pid is None:
                        continue
                    kind = dep.get("dependency_type")
                    if kind == "required" and dep_pid not in self.chosen:
                        dp = self.projects.get(dep_pid) or self.project(dep_pid)
                        self.notes.append("%s requires %s: added to the pack" % (self.title(pid), dp["title"]))
                        self.add({"slug": dp["slug"], "required": entry.get("required", False),
                                  "why": "Required by " + self.title(pid)}, auto=True)
                        changed = True
                    elif kind == "incompatible" and dep_pid in self.chosen:
                        self.problems.append(("ERROR", "%s is incompatible with %s" % (self.title(pid), self.title(dep_pid))))

    def title(self, pid):
        return self.projects[pid]["title"]


def build_index(spec, resolver):
    files = []
    for pid, (entry, v) in resolver.chosen.items():
        f = primary_file(v)
        env = "required" if entry.get("required") else "optional"
        files.append({
            "path": "mods/" + f["filename"],
            "hashes": {"sha1": f["hashes"]["sha1"], "sha512": f["hashes"]["sha512"]},
            "env": {"client": env, "server": "unsupported"},
            "downloads": [f["url"]],
            "fileSize": f["size"],
        })
    files.sort(key=lambda x: x["path"])
    return {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": spec["version"],
        "name": spec["name"],
        "summary": spec["summary"],
        "files": files,
        "dependencies": {"minecraft": spec["minecraft"], "fabric-loader": spec["loader_version"]},
    }


def verify(index):
    ok = True
    for f in index["files"]:
        req = urllib.request.Request(f["downloads"][0], headers={"User-Agent": USER_AGENT})
        with urllib.request.urlopen(req, timeout=120) as r:
            data = r.read()
        good = hashlib.sha512(data).hexdigest() == f["hashes"]["sha512"] and len(data) == f["fileSize"]
        print("  %-48s %s" % (f["path"], "ok" if good else "HASH MISMATCH"))
        ok &= good
    return ok


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--verify", action="store_true")
    ap.add_argument("--no-wrock", action="store_true")
    ap.add_argument("--game-dir", default=os.path.join(os.path.expanduser("~"), ".minecraft", "wrock"))
    args = ap.parse_args()

    with open(os.path.join(ROOT, "tools", "modpack.json")) as fh:
        spec = json.load(fh)
    r = Resolver(spec)
    for entry in spec["mods"]:
        r.add(entry)
    r.resolve_dependencies()

    print("Wrock Pack for Minecraft %s (%s %s)\n" % (spec["minecraft"], spec["loader"], spec["loader_version"]))
    print("%-28s %-26s %-9s %s" % ("Mod", "Version", "Env", "License"))
    for pid, (entry, v) in sorted(r.chosen.items(), key=lambda kv: r.title(kv[0]).lower()):
        lic = (r.projects[pid].get("license") or {}).get("id", "?")
        print("%-28s %-26s %-9s %s" % (r.title(pid)[:28], v["version_number"][:26],
                                       "required" if entry.get("required") else "optional", lic))
    if r.notes:
        print("\nNotes:")
        for n in r.notes:
            print("  - " + n)
    print("\nIncompatibilities:" if r.problems else "\nIncompatibilities: none")
    for sev, msg in r.problems:
        print("  [%s] %s" % (sev, msg))

    out = os.path.join(ROOT, "build", "modpack")
    os.makedirs(out, exist_ok=True)
    libs = os.path.join(ROOT, "build", "libs")
    jars = sorted(f for f in (os.listdir(libs) if os.path.isdir(libs) else [])
                  if f.startswith("wrock-client-") and f.endswith(".jar") and not f.endswith("-sources.jar"))
    if len(jars) == 1 and not args.no_wrock:
        # The pack's version follows the Wrock jar it ships (wrock-client-1.2.jar -> 1.2).
        spec["version"] = jars[0][len("wrock-client-"):-len(".jar")]
    index = build_index(spec, r)
    with open(os.path.join(out, "modrinth.index.json"), "w") as fh:
        json.dump(index, fh, indent=2)

    mrpack = os.path.join(out, "wrock-pack.mrpack")
    with zipfile.ZipFile(mrpack, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2))
        if not args.no_wrock:
            if len(jars) == 1:
                z.write(os.path.join(libs, jars[0]), "overrides/mods/" + jars[0])
            elif jars:
                sys.exit("More than one Wrock jar in build/libs (%s); run ./gradlew clean build" % ", ".join(jars))
            else:
                print("\nNote: no wrock-client jar in build/libs (run ./gradlew build); pack built without Wrock's jar")

    version_id = "fabric-loader-%s-%s" % (spec["loader_version"], spec["minecraft"])
    profile = {"profiles": {"wrock-client": {
        "name": "Wrock Client",
        "type": "custom",
        "icon": "Furnace",
        "lastVersionId": version_id,
        "gameDir": args.game_dir,
        "javaArgs": "-Xmx4G -XX:+UseG1GC",
    }}}
    with open(os.path.join(out, "launcher_profile.json"), "w") as fh:
        json.dump(profile, fh, indent=2)

    with open(os.path.join(out, "CREDITS.md"), "w") as fh:
        fh.write("# Wrock Pack credits\n\nEvery mod belongs to its authors and is downloaded from Modrinth, "
                 "never redistributed inside Wrock's jar.\n\n| Mod | Why | License | Link |\n|---|---|---|---|\n")
        for pid, (entry, v) in sorted(r.chosen.items(), key=lambda kv: r.title(kv[0]).lower()):
            p = r.projects[pid]
            fh.write("| %s | %s | %s | https://modrinth.com/mod/%s |\n" % (
                p["title"], entry.get("why", ""), (p.get("license") or {}).get("id", "?"), p["slug"]))

    print("\nWrote %s\n      %s\n      %s\n      %s" % (
        os.path.relpath(os.path.join(out, "modrinth.index.json"), ROOT), os.path.relpath(mrpack, ROOT),
        os.path.relpath(os.path.join(out, "launcher_profile.json"), ROOT),
        os.path.relpath(os.path.join(out, "CREDITS.md"), ROOT)))
    print("Launcher profile needs the Fabric installer's %s version installed first." % version_id)

    ok = not any(sev == "ERROR" for sev, _ in r.problems)
    if args.verify:
        print("\nVerifying downloads:")
        ok &= verify(index)
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
