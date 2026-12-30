# Status

Up to date on 30 December 2026. How we work is in `CLAUDE.md`; what each version changed is in `CHANGELOG.md`.

**Newest released test version: 0.3.0-rc5** (`f6cce9e`), kit 39 (`243a43c`). There is no full release.

**0.3.0-rc6 is built and waits for Paul's word:** kit 40 (`56e4fca`), on `firelight-kit`, not released, because it changes backups. On his yes the newest commit of `firelight-kit` goes to `release-0.3.0`.

## List for the next version

Paul adds to it until he says "start". It is empty.

## Open

- **For Paul:** the backup before an update is also made when "Weekly backup" is off, because the guide says "every update". And if a Hearth folder was there once and is gone for good, Woodpile asks at each update, because it can't tell that from a card that is out.
- **Watch only:** on 29 December the tests on the newest Android stood still once, without a reason found. It never came back; if it does, the log says which test it was (`tools/on-android.sh`).
- **Known limits,** in the readme: "solid" RAR 4 archives can't be unpacked (libarchive can't), and with a wrong password some 7z archives look damaged.

## Only Paul can try

He hasn't said yet which of these he has tried.

- Copy and move to a real SD card, also many files, and pull the card out during a copy. The search on that card.
- Videos in several formats, one the device can't play by itself, subtitles, and music with the screen off.
- Android's own parts: "Open with", installing an APK, a long copy in the background.
- A real update: the backup in the Hearth folder, and the question while its SD card is out. It can be tried from rc6 to the version after it, because the installed version makes the backup.
- Match Hearth with the real Hearth. L1 as Shift, and R1 and L1 between keys and results in the search.
- The green icon, the splash after "Run the setup again", and an update from one test version to the next.
- The setup on a real phone held upright.

## Paul's decisions that stand nowhere else

- One app for files and media, not two. It opens media from their folders and is no library by artist or cover.
- The names, the 30 days in the trash, and the green icon, an exception to the guide's warm colours.
- Empty and error pages show an icon that fits, else the logo, never a coal. "Woodpile can't see your files yet" keeps the logo.
- Settings pages Files, Player and Hearth before the shared three; Match Hearth starts switched off; "Restore a backup" belongs in the setup's step Files.
- The words, order and timing of the setup, the tour and the splash are decided.
- Versions carry the family's number, 0.3.0, not one of their own.
- The APK holds only arm64-v8a. The device's own decoder always comes first.
- Compose stays exactly Hearth's version, and so does targetSdk. Kotlin and compileSdk are newer than Hearth's, because the player needs it.

## Decided against, and why

- **7-Zip, unRAR and junrar:** their licence for RAR doesn't fit the GPL, as we read it. So libarchive does the work, Commons Compress opens locked 7z, and `RarUnlock.kt` is our own code for locked RAR. Packing RAR isn't possible for the same reason.
- **mpv:** a second player engine beside Media3. Next Player and nextlib are the pattern instead, under the GPL like Woodpile.
- **An older nextlib, to keep Hearth's Kotlin:** it has no AV1 and no styled or picture subtitles. The newer one adds about 13 MB.
- **`Files.getFileStore` and calls newer than Android 12 in `core`:** rc1 couldn't copy at all because of the first. `tools/too-new.py` stops the build at both.
- **Not in 0.3.0:** files on a network or in a cloud, editing texts and pictures, and hiding files behind a password (Paul's decision).

## Later, each only on Paul's word

- **Root access.** Planned: libsu, so no file name ever goes into a shell command; read only until the person allows changes, and again after leaving; the old file is copied before a change; its switch joins the setup's step Extras. There is no root code yet. Its three screens are drawn on Paul's canvas "File app in firelight".
- **The full 0.3.0.** The order of the apps: Ember, Wildfire and Woodpile first, then Cauldron and Skewer, then Hearth, and Roost last. Each one only when Paul says so. Merging to `main`: keep the readme of `main`, it is the newer one, and change its lines about the branch and "six apps" (with Roost there are seven).
- **Google's check of developers from 2027 on** concerns all seven apps. The guide chat takes care of it; there is nothing to do here.
- **For all apps together,** such as Android's text size or the branch's new name: the kit's own `docs/STATUS.md`. Woodpile ignores Android's text size today (`ui/Root.kt`).
