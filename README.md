# Woodpile

[![Latest release](https://img.shields.io/github/v/release/robsretroroom/woodpile_files?include_prereleases&label=release)](../../releases)
[![Build](https://img.shields.io/github/actions/workflow/status/robsretroroom/woodpile_files/build.yml?branch=release-0.3.0&label=build)](../../actions)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84)

A controller-first file app for Android handhelds, made to go with [Hearth](https://github.com/robsretroroom/hearth_frontend) and just as usable on its own.
Files, archives, pictures, music and videos, with a controller, a finger or both.

> **Test versions.** 0.3.0 "Firelight" is Woodpile's first version, and it is out as test versions. Keep a copy of what matters to you while you try it, and please report what works and what does not.

## What it does

- **Files.** Copy, move, rename, share and delete, also between the device and an SD card. A copy is compared with its original, and when you move a file the original goes only after that. Deleted files stay in the trash for 30 days.
- **Archives.** Look into zip, 7z, RAR, tar and more as if they were folders, unpack all or a part, also with a password. Pack zip, 7z and tar.gz.
- **Pictures, music, videos.** The device's own decoders come first; FFmpeg's step in for what the device can't play. Subtitles in the video or beside it.
- **Room.** What takes it up, files that are there twice, old installers, the biggest files.
- **The Hearth folder.** Woodpile changes something in it only when you ask for it, and says which app needs a save or a backup first.

Woodpile uploads nothing. It goes online only to look for a new version on GitHub, and you can turn that off.

## Install

1. Open the [Releases page](../../releases) and download `Woodpile-<version>.apk`.
2. Check the download against the `.sha256` file next to it.
3. Allow installs from your browser or file manager when Android asks, then install.

Woodpile needs **Android 12 or newer** on a 64-bit ARM device (arm64).

## With Hearth

With Match Hearth on, Woodpile takes its theme, accent colour and sound volume from Hearth.

## Known limits

- In 0.3.0-rc1 Android refuses every copy. That is fixed for rc2.
- Solid RAR archives of the old format (RAR 4) can't be unpacked, and very old locked ones can't be opened.
- With a wrong password some 7z archives look damaged.

## The Firelight family

Woodpile is one of six Android apps that share one design, Firelight, and all work with a controller. Each one also works without the others.

| App | What it is |
| --- | --- |
| [Hearth](https://github.com/robsretroroom/hearth_frontend) | Launcher and library for retro games |
| [Cauldron](https://github.com/robsretroroom/cauldron_emulator) | Emulator for classic systems |
| [Skewer](https://github.com/robsretroroom/skewer_native) | Runs Switch games you dumped yourself, a fork of Peanuts Native |
| [Ember](https://github.com/robsretroroom/ember_keyboard) | On-screen keyboard |
| [Wildfire](https://github.com/robsretroroom/wildfire_browser) | Web browser |
| **Woodpile** | File app |

The design guide and the shared building blocks have their own repository, [firelight_kit](https://github.com/robsretroroom/firelight_kit).

## Build

The code of 0.3.0 is on the branch [`release-0.3.0`](../../tree/release-0.3.0); `main` holds only this page and the licence so far. After cloning that branch:

    git submodule update --init firelight_kit
    gradle :app:assembleDebug

The Firelight kit is a submodule, and GitHub's ZIP files don't contain it. The tests of files and archives need libarchive for your computer: `tools/host-libarchive.sh build/host`, then `gradle :core:test`.

## Licence

GNU General Public License v3.0. See [LICENSE](LICENSE). What Woodpile is built with is in [NOTICE.md](../../blob/release-0.3.0/NOTICE.md).
