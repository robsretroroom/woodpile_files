# Status

Up to date on 31 December 2026. How we work is in `CLAUDE.md`; what each version changed is in `CHANGELOG.md`.

**Newest test version: 0.3.0-rc9** (`b21eb47`), kit 41 (`d5612c8`). Everything of 0.3.0 is on `firelight-kit` and `release-0.3.0`. There is no full release.


## Handover (31 December 2026, for the next chat)

**0.3.0-rc10 is not released, and nothing is publishing.** Paul said "start" for finishing and releasing it: a pre-release, from here, once the steps under "Left" are done. `versionName` and `versionCode` (10) are set already. The newest release is still rc9.

**Done**

- All of kit 42 (`cbb11ad`), pushed as `d837b57`: GitHub passed everything there (321 screen and logic tests, 78 for files and archives, 13 on each of the two Androids). `docs/checklist.md`, "Kit 42", says what is where.
- Paul's two faults, written after that commit. GitHub passed everything on `e1cee8f`: 350 screen and logic tests, 78 for files and archives, 13 on each of the two Androids.
  1. *The tour's card never covers what it explains* (`ui/Tour.kt`, `ui/HomeScreen.kt`, `TourTest`). The page scrolls first, then the card stands beside, above or below. Two storages that don't fit give a frame round the first only; many pinned folders give a frame round as many rows as fit.
  2. *Every action by finger without a controller* (`ui/FolderScreen.kt`, `ui/HomeScreen.kt`, `ui/ArchiveScreen.kt`, `RowDots` in `ui/Common.kt`). `ReachTest` has no list of gaps any more.
- Nothing in `core/`, and nothing that copies, moves, packs, unpacks or deletes, was changed. The archive's main button hands the marked names to the question that was there already.

**Our own choices, to tell Paul in the report**

- The tour's first card can't fit beside the folder opened last on 4:3 and square: the tile and the card together are higher than the screen. While that card shows, the tile lists fewer of the newest files (two or one, not three). Afterwards it is as before.
- Where 12 from the screen's edge is too much, the card goes to 4; on the smallest 16:9 screen (640 x 360) it can be 360 wide, not 400.

**Looked at,** on `e1cee8f` and `bc0e908`: all changed pictures, and every changed screen on 16:9, the smallest 16:9, 4:3, square, and phones 412 and 360 wide, one of them also sideways, by touch and with a controller, with large letters, a very long folder name, 100 marked files and 11 pinned folders. Exactly the expected pictures changed (12, and 4 new). `docs/firelight-pictures/` still has the old ones.

**Stopped before the release, waiting for Paul's answer**

1. *The tour's light reaches into the header,* on 4:3 and square, when the page stands right below it: the hole is 12 larger than the item, and the foot of the "p" in "Woodpile" shines (`tour_1_43`). Proposed: the hole ends where the page begins (`HomeScreen.view`), as in Wildfire.
2. *Card 4 of the tour, square with a controller:* the hint "A Next" lies on the dimmed "Trash". The hints are the same as in rc9. Proposed: no "Trash" there where the hints need its place.
3. *A folder on a narrow screen without a controller:* beside the new "View" there is often no room for the line with place, number of files and order, and the kit leaves it out whole. Proposed: it stays so; the order still stands on its button.

**Left**

1. Build what Paul says to the three points, each with a test, and look at the tour again on 4:3 and square.
2. Push to `firelight-kit` without `[skip ci]`, read the log, save the pictures.
3. When every test ran and passed and only the expected pictures changed, push the same commit to `release-0.3.0`, and check the release, its APK and its checksum. Stop and report first if code for copying, moving, packing, unpacking or deleting had to change after all.
4. Take this section out, name rc10 as the newest version, and report: ten lines at most, with one sheet of the new pictures.

**Paul's decisions that stood only in the chat**

- The closing message in the setup stays 12 above the large buttons. It may lie over the step's text or a card for its 3 seconds; that is no overlap. It never covers the buttons (the newest guide says so).
- "Cancel" alone, while the confirm button is learned, stays glass. He decides that for all apps together.
- The new finger buttons are only there on a narrow screen without a controller: "View" at the right of a folder's header, not while marking; the three dots at the right of "All" while marking; three dots on every row of an archive, not while marking; "Unpack 2 marked" in place of "Unpack all", without "Add files". Holding works everywhere, also with A: the folder opened last, a storage and a pinned folder open the menu of X.
- The tour's frame never lies over the hints, unless the card explains something in that bar. After the tour the page and the focus are where they were.
- "About this setting" is 244 wide and its letters never get smaller; a text that doesn't fit is shortened, and he sees old and new.
- The first press for closing asks, the second leaves with `moveTaskToBack`, never `finish`.

## List for the next version

Paul adds to it until he says "start". Nothing is on it beyond the handover above.


## Open

- **Our reading of kit 42, unless Paul says otherwise:** "Cancel" alone, while the confirm button is learned, stays glass, because no main button stands beside it. The round arrow on a file from another app leads into Woodpile; B and Android's back lead to that app.
- **Known, not a fault:** in Fontconfig's licence a few parts are comments of source code, with a star before each line. They keep their lines, because joining them would put stars into the sentences.
- **Our reading of kit 41, unless Paul says otherwise:** marked files have no main action, so none of their four buttons has it.
- **Watch only:** on 29 December the tests on the newest Android stood still once, without a reason found. It never came back; if it does, the log says which test it was (`tools/on-android.sh`).
- **Known limits,** in the readme: "solid" RAR 4 archives can't be unpacked (libarchive can't), and with a wrong password some 7z archives look damaged.

## Only Paul can try

He hasn't said yet which of these he has tried.

- Copy and move to a real SD card, also many files, and pull the card out during a copy. The search on that card.
- Videos in several formats, one the device can't play by itself, subtitles, and music with the screen off.
- Android's own parts: "Open with", installing an APK, a long copy in the background.
- A real update: the backup in the Hearth folder, and the question while its SD card is out. It can be tried now, from rc6, rc7 or rc8 to rc9, because the installed version makes the backup.
- Closing with the real back gesture, and a file opened from another app: does one step back lead there?
- Match Hearth with the real Hearth. L1 as Shift, and R1 and L1 between keys and results in the search.
- The green icon, the splash after "Run the setup again", and an update from one test version to the next.
- The setup on a real phone held upright, by touch and with a controller. The top beside a real camera, also with a window open. The large buttons at the bottom of the pages, and the hints with a finger.

## Paul's decisions that stand nowhere else

- One app for files and media, not two. It opens media from their folders and is no library by artist or cover.
- The names, the 30 days in the trash, and the green icon, an exception to the guide's warm colours.
- The backup before an update is also made when "Weekly backup" is off. When a Hearth folder was there once and is gone, Woodpile asks at every update.
- Empty and error pages show an icon that fits, else the logo, never a coal. "Woodpile can't see your files yet" keeps the logo.
- Settings pages Files, Player and Hearth before the shared three; Match Hearth starts switched off; "Restore a backup" belongs in the setup's step Files.
- In the setup only "Next" and the last step's "Open my files" have the accent; "Skip" is a glass button. Windows in the setup show no hints. "Confirm button" is a card when it stands alone and a row below Hearth's rows; the other apps follow it.
- Licences leave out lines made only of dashes or equals signs.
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
