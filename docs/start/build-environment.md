---
description: "Setting up macOS or Linux with Docker and adb to dump, build and install firmware packages for the Navifly OD9 and other JCAC10003 (AC8227L) head units."
---

# Build environment

Dumping a unit needs only `adb`. Building a package or an app needs two Docker images, which hold every other tool, so the same commands run on macOS and on Linux. This page lists what to install on the computer and which image each step uses; [Building your own package](../guides/repacking.md) and the [modification pages](../modifications/index.md) refer back to it.

## On the computer

- **Docker.** On macOS install [Docker Desktop for Mac](https://docs.docker.com/desktop/setup/install/mac-install/); on Linux install [Docker Engine](https://docs.docker.com/engine/install/) for your distribution. The steps here use only `docker build` and `docker run`.
- **git**, to clone this repository.
- **Android platform-tools** (`adb`), from [Google's platform-tools page](https://developer.android.com/tools/releases/platform-tools) or your package manager. The unit runs Android 8.1, and a recent `adb` works against it. The `od9-tools` image also contains `adb`, so the commands work inside the container too, as long as it can reach the unit's address on TCP 5555.
- **Disk space**: about 10 GB for the unpacked stock package, the system images and the build output.
- **A network route to the unit.** ADB runs over Wi-Fi ([Connecting and dumping](../guides/dumping.md)), so the computer and the unit share a network, or the computer's subnet can reach the unit's address on TCP 5555.

## Get the repository

```bash
git clone <this repository> od9 && cd od9
```

All commands on these pages run from the top of the repository.

## The two build images

| Image | Built from | Used for |
|---|---|---|
| `od9-tools` | `tools/Dockerfile` (Debian bookworm) | Unpacking the stock package, the recovery patch, staging recipes, building and signing packages, every script in `tools/` |
| `od9-dsp-build` | `apps/dsp/Dockerfile` (JDK 17, Android SDK platform 27, build tools, NDK) | Compiling Java and native code for the unit: the DSP app and its effect library, the boot job, the `METAZONE` tool |

Build each once:

```bash
docker build -t od9-tools tools/
docker build -t od9-dsp-build apps/dsp/
```

Building `od9-dsp-build` downloads the Android SDK and accepts its licences. The image is `linux/amd64`, so on an Apple silicon Mac Docker runs it under emulation, which makes builds slower but changes nothing else.

Start a shell in `od9-tools` with the repository mounted:

```bash
docker run --rm -it --privileged -v "$PWD":/work -w /work od9-tools
```

`--privileged` is needed only for the loop-mount route (`plan_mount.sh`); the default route through `sysedit.py` runs without it. The container runs as root, which the recovery patch needs to keep the ramdisk's file owners. `od9-dsp-build` runs one command at a time, for example `docker run --rm -v "$PWD":/work -w /work/recipes/boot-job od9-dsp-build ./build.sh`.

On a Debian or Ubuntu host the `od9-tools` packages can be installed directly instead; [tools/README.md](../../tools/README.md) lists them, and what Fedora lacks.

## Keys

The packages are signed with the public AOSP test key, and the patched apps with the public AOSP platform key ([Keys and passwords](../software/keys-and-passwords.md#signing-keys)). [Building your own package](../guides/repacking.md#unpack-the-inputs) fetches both into `in/keys/`. `.gitignore` excludes every `keys/` directory and every `*.pk8` and `*.key.pem` file, so the keys cannot be committed by accident; keep it that way.
