# Woodpile

A file app for Android 12 and newer that works with a controller, a finger or both: files, archives, pictures, music and videos.
It belongs to the Firelight family beside [Hearth](https://github.com/robsretroroom/hearth_frontend), and works without it too.

> **Test version.** Keep a copy of what matters to you while you try it.

## What it does

- **Files.** Copy, move, rename, share and delete, also between the device and an SD card. A copy is compared with its original, and when you move a file the original goes only after that. Deleted files stay in the trash for 30 days.
- **Archives.** Look into zip, 7z, RAR, tar and more as if they were folders, unpack all or a part, also with a password. Pack zip, 7z and tar.gz.
- **Pictures, music, videos.** The device's own decoders come first; FFmpeg's step in for what the device can't play. Subtitles in the video or beside it.
- **Room.** What takes it up, files that are there twice, old installers, the biggest files.
- **The Hearth folder.** Woodpile changes something in it only when you ask for it, and says which app needs a save or a backup first.

Woodpile uploads nothing. It goes online only to look for a new version on GitHub, and you can turn that off.

## Known limits

- Solid RAR archives of the old format (RAR 4) can't be unpacked, and very old locked ones can't be opened.
- With a wrong password some 7z archives look damaged.

## Building it

    git submodule update --init firelight_kit
    gradle :app:assembleDebug

The tests of files and archives need libarchive for your computer: `tools/host-libarchive.sh build/host`, then `gradle :core:test`.

GPL 3.0, see [LICENSE](LICENSE). What it is built with: [NOTICE.md](NOTICE.md).
