#!/usr/bin/env python3
"""Apply the PR #49 follow-up fixes without relying on patch context.

Usage (from the repo root, on PR #49's branch):
    python3 apply_pr49_fixes.py           # dry run: reports what would change
    python3 apply_pr49_fixes.py --write   # applies, only if EVERY file checks out

Safety: each ModrinthRestartHelper.java must be exactly the known PR #49
version (or already the new one). If any file differs, nothing is written.
Line endings (LF/CRLF) are preserved. Safe to run twice.
"""
import glob, hashlib, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
OLD_MD5 = "bee7e3532cc451be0f6879ed5f98771c"   # PR #49 helper (all six copies)
NEW_MD5 = "3ca1b5c68e074805f92fbf9e9384c9d5"   # fixed helper

def md5(b): return hashlib.md5(b).hexdigest()

def load(path):
    raw = open(path, "rb").read()
    crlf = b"\r\n" in raw
    return raw.replace(b"\r\n", b"\n"), crlf

def dump(data, crlf):
    return data.replace(b"\n", b"\r\n") if crlf else data

new_helper = open(os.path.join(HERE, "ModrinthRestartHelper.java"), "rb").read().replace(b"\r\n", b"\n")
assert md5(new_helper) == NEW_MD5, "ModrinthRestartHelper.java next to this script is not the expected file"

plan, problems = [], []

# 1. helpers: full-file replacement, only from the exact known version
helpers = sorted(glob.glob("**/ModrinthRestartHelper.java", recursive=True))
if len(helpers) != 6:
    problems.append(f"expected 6 ModrinthRestartHelper.java files, found {len(helpers)}")
for p in helpers:
    data, crlf = load(p)
    m = md5(data)
    if m == NEW_MD5:
        print(f"  skip (already applied): {p}")
    elif m == OLD_MD5:
        plan.append((p, dump(new_helper, crlf)))
    else:
        problems.append(f"{p}: differs from the known PR #49 helper (md5 {m}); not touched")

# 2. updaters: exact-substring edits with asserts
ups = sorted(glob.glob("**/*BeltUpdater.java", recursive=True))
if len(ups) != 6:
    problems.append(f"expected 6 updater files, found {len(ups)}")
for p in ups:
    data, crlf = load(p)
    s = data.decode("utf-8")
    if "stagedDigest" in s:
        print(f"  skip (already applied): {p}")
        continue
    neo = "NeoForge" in p
    gd = "FMLPaths.GAMEDIR.get()" if neo else "FabricLoader.getInstance().getGameDir()"
    old_call = (f"        ModrinthRestartHelper.installAndRestart({gd}, stagedJar, installedJar);\n" if neo else
                f"        ModrinthRestartHelper.installAndRestart(\n                {gd}, stagedJar, installedJar);\n")
    need = ["    private static volatile Path stagedJar;", "stagedJar = stage;", old_call]
    missing = [n.strip()[:50] for n in need if s.count(n) != 1]
    if missing:
        problems.append(f"{p}: expected text not found exactly once: {missing}")
        continue
    s = s.replace("    private static volatile Path stagedJar;",
                  "    private static volatile Path stagedJar;\n    private static volatile String stagedDigest;", 1)
    s = s.replace("stagedJar = stage;", "stagedJar = stage;\n                stagedDigest = expected;", 1)
    s = s.replace(old_call, f'''        try {{
            ModrinthRestartHelper.installAndRestart({gd}, stagedJar, installedJar, stagedDigest);
        }} catch (ModrinthRestartHelper.UnsupportedEnvironmentException unsupported) {{
            // Not a Windows/Modrinth profile: keep the verified file staged and
            // let the player finish the swap by hand.
            if (!java.awt.Desktop.isDesktopSupported())
                throw new IOException(unsupported.getMessage()
                        + " Replace the old mod JAR with universalutilitybelt.update in the mods folder manually.");
            java.awt.Desktop.getDesktop().open(stagedJar.getParent().toFile());
            status = "Update staged";
            detail = "Automatic restart is unavailable here. Close Minecraft, replace the old mod JAR with universalutilitybelt.update, then relaunch.";
            return;
        }}
''', 1)
    plan.append((p, dump(s.encode("utf-8"), crlf)))

if problems:
    print("\nNOT APPLIED. Nothing was written. Problems:")
    for x in problems: print("  -", x)
    sys.exit(2)
for p, _ in plan: print(("  would change: " if "--write" not in sys.argv else "  writing:      ") + p)
if "--write" in sys.argv:
    for p, b in plan: open(p, "wb").write(b)
    print(f"\nDone: {len(plan)} file(s) updated.")
else:
    print(f"\nDry run: {len(plan)} file(s) would change. Re-run with --write to apply.")
