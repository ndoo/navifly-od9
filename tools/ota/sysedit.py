#!/usr/bin/env python3
"""Apply an edit plan to an ext4 system image with debugfs, in place.

usage: sysedit.py <system.img> <plan>

Plan lines (paths inside the image, relative to the partition root, e.g. /app/X):
  rm <path>                 remove a file or a directory tree
  mkdir <path>              create a directory
  put <host-file> <path>    write a file
  tree <host-dir> <path>    create <path> and copy <host-dir> into it recursively
Blank lines and lines starting with # are ignored. Host paths are relative to the
plan file's directory.

New inodes get uid/gid 0, mode 0755 (dirs) / 0644 (files) and the
u:object_r:system_file:s0 SELinux label, matching /system/app and /system/priv-app
in the stock image. Every put is read back and compared by sha256, and the directory
it lands in gets the current time as its modification time.
"""
import hashlib
import os
import shutil
import subprocess
import sys
import tempfile
import time

CTX = b"u:object_r:system_file:s0\0"


def debugfs_ro(img, cmd):
    return subprocess.run(["debugfs", "-R", cmd, img], capture_output=True, text=True).stdout


def exists(img, path):
    return "Inode:" in debugfs_ro(img, "stat " + path)


def listdir(img, path):
    out = []
    for line in debugfs_ro(img, "ls -p " + path).splitlines():
        f = line.strip().split("/")
        if len(f) < 7 or f[5] in (".", ".."):
            continue
        out.append((f[5], f[2].startswith("04")))
    return out


def rm_cmds(img, path):
    cmds = []
    for name, is_dir in listdir(img, path):
        child = path.rstrip("/") + "/" + name
        cmds += rm_cmds(img, child) if is_dir else ["rm " + child]
    return cmds + ["rmdir " + path]


def label(path, mode, ctx_file):
    return ["set_inode_field %s mode %s" % (path, mode),
            "set_inode_field %s uid 0" % path,
            "set_inode_field %s gid 0" % path,
            "ea_set -f %s %s security.selinux" % (ctx_file, path)]


def sha256_file(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for b in iter(lambda: f.read(1 << 20), b""):
            h.update(b)
    return h.hexdigest()


def main():
    img, plan = sys.argv[1], sys.argv[2]
    base = os.path.dirname(os.path.abspath(plan))
    tmp = tempfile.mkdtemp()
    ctx = os.path.join(tmp, "ctx")
    open(ctx, "wb").write(CTX)
    cmds, removed, written, made, touched = [], [], [], set(), set()

    def mkdir(path):
        made.add(path)
        cmds.append("mkdir " + path)
        cmds.extend(label(path, "040755", ctx))

    def put(src, path):
        if any(c.isspace() for c in src + path):
            sys.exit("whitespace in path: %s" % src)
        cmds.append("write %s %s" % (src, path))
        cmds.extend(label(path, "0100644", ctx))
        written.append((src, path))
        made.add(path)
        touched.add(os.path.dirname(path) or "/")

    for n, line in enumerate(open(plan), 1):
        f = line.split()
        if not f or f[0].startswith("#"):
            continue
        op, args = f[0], f[1:]
        if op == "rm" and len(args) == 1:
            p = args[0]
            if not exists(img, p):
                sys.exit("line %d: %s not in image" % (n, p))
            is_dir = "Type: directory" in debugfs_ro(img, "stat " + p)
            cmds.extend(rm_cmds(img, p) if is_dir else ["rm " + p])
            removed.append(p)
        elif op == "mkdir" and len(args) == 1:
            mkdir(args[0])
        elif op == "put" and len(args) == 2:
            put(os.path.join(base, args[0]), args[1])
        elif op == "tree" and len(args) == 2:
            src = os.path.join(base, args[0])
            if not os.path.isdir(src):
                sys.exit("line %d: %s is not a directory" % (n, src))
            mkdir(args[1])
            for root, dirs, files in os.walk(src):
                dirs.sort()
                rel = os.path.relpath(root, src)
                dst = args[1] if rel == "." else args[1] + "/" + rel
                for d in dirs:
                    mkdir(dst + "/" + d)
                for fn in sorted(files):
                    put(os.path.join(root, fn), dst + "/" + fn)
        else:
            sys.exit("line %d: cannot parse: %s" % (n, line.rstrip()))

    # Android reuses its parsed copy of an app while the app directory's mtime is older
    now = time.strftime("%Y%m%d%H%M%S", time.gmtime())
    for d in sorted(touched):
        cmds.append("set_inode_field %s mtime %s" % (d, now))
    script = os.path.join(tmp, "cmds")
    open(script, "w").write("\n".join(cmds) + "\n")
    r = subprocess.run(["debugfs", "-w", "-f", script, img], capture_output=True, text=True)
    errs = [ln for ln in r.stderr.splitlines() if ln.strip() and not ln.startswith("debugfs ")]
    if r.returncode or errs:
        sys.exit("debugfs failed:\n" + "\n".join(errs[:20]))

    for p in removed:
        if p not in made and exists(img, p):
            sys.exit("still present after rm: " + p)
    back = os.path.join(tmp, "back")
    for src, path in written:
        if os.path.exists(back):
            os.unlink(back)
        debugfs_ro(img, "dump %s %s" % (path, back))
        if not os.path.exists(back) or sha256_file(back) != sha256_file(src):
            sys.exit("read-back mismatch: " + path)
        if CTX.rstrip(b"\0").decode() not in debugfs_ro(img, "ea_get %s security.selinux" % path):
            sys.exit("label missing: " + path)
    shutil.rmtree(tmp)
    print("sysedit: removed %d paths, wrote %d files" % (len(removed), len(written)))


if __name__ == "__main__":
    main()
