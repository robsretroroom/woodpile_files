# Status

Up to date on 31 December 2026. How we work is in `CLAUDE.md`; what each version changed is in `CHANGELOG.md`.

**Newest test version: 0.3.0-rc10** (`d5d1bb9`), kit 42 (`cbb11ad`). Everything of 0.3.0 is on `firelight-kit` and `release-0.3.0`. There is no full release.

## List for the next version

Paul adds to it until he says "start".

- With a controller on a narrow screen the line beside a folder's name reads "SD card, " with a loose comma for the first moment, until the files are counted. It was like that before rc10.
- **Paul, 31 December:** on the first screen the page moves a little when the focus goes to "Pin a folder" or "Free up space". Cause: held sideways the page is 356 high, and on 1920 x 1080 there is room for 354.67, so it can scroll by 1.33 (3 pixels) and `follow` does it. The tests' 1280 x 720 has room for 358.6 and never showed it. Proposed, not decided: where the page is too long by 12 or less, the row of tiles (272) gets lower by exactly that, and nothing scrolls. With a test on 1920 x 1080 and on a phone held sideways.

## Open

- **Our own choices in rc10, unless Paul says otherwise:** on 4:3 and square the tile of the folder opened last lists one or two of the newest files while the tour's first card shows, not three. Where 12 from the screen's edge is too much, the tour's card goes to 4; on the smallest 16:9 screen it can be 360 wide. A storage itself has no place to name, so there the line is only the number.
- **Our reading of kit 42, unless Paul says otherwise:** the round arrow on a file from another app leads into Woodpile; B and Android's back lead to that app.
- **Known, not a fault:** in Fontconfig's licence a few parts are comments of source code, with a star before each line. They keep their lines, because joining them would put stars into the sentences.
- **Our reading of kit 41, unless Paul says otherwise:** marked files have no main action, so none of their four buttons has it.
- **Watch only:** on 29 December the tests on the newest Android stood still once, without a reason found. It never came back; if it does, the log says which test it was (`tools/on-android.sh`).
- **Known limits,** in the readme: "solid" RAR 4 archives can't be unpacked (libarchive can't), and with a wrong password some 7z archives look damaged.

## Only Paul can try

He hasn't said yet which of these he has tried.

- Copy and move to a real SD card, also many files, and pull the card out during a copy. The search on that card.
- Videos in several formats, one the device can't play by itself, subtitles, and music with the screen off.
- Android's own parts: "Open with", installing an APK, a long copy in the background.
- A real update: the backup in the Hearth folder, and the question while its SD card is out. It can be tried now, from rc6, rc7, rc8 or rc9 to rc10, because the installed version makes the backup.
- Closing with the real back gesture, and a file opened from another app: does one step back lead there?
- Match Hearth with the real Hearth. L1 as Shift, and R1 and L1 between keys and results in the search.
- The green icon, the splash after "Run the setup again", and an update from one test version to the next.
- The setup on a real phone held upright, by touch and with a controller. The top beside a real camera, also with a window open. The large buttons at the bottom of the pages, and the hints with a finger.

## Paul's decisions that stand nowhere else

- The closing message in the setup stays 12 above the large buttons. It may lie over the step's text or a card for its 3 seconds; that is no overlap. It never covers the buttons (the newest guide says so).
- "Cancel" alone, while the confirm button is learned, stays glass. He decides that for all apps together.
- The new finger buttons are only there on a narrow screen without a controller: "View" at the right of a folder's header, not while marking; the three dots at the right of "All" while marking; three dots on every row of an archive, not while marking; "Unpack 2 marked" in place of "Unpack all", without "Add files". Holding works everywhere, also with A: the folder opened last, a storage and a pinned folder open the menu of X.
- The tour's frame never lies over the hints, unless the card explains something in that bar. After the tour the page and the focus are where they were.
- "About this setting" is 244 wide and its letters never get smaller; a text that doesn't fit is shortened, and he sees old and new.
- The first press for closing asks, the second leaves with `moveTaskToBack`, never `finish`.
- The tour's light ends where the page begins, once the page has scrolled. "Trash" is left out only under a card of the tour whose hints need its place, never under the last card and never outside the tour.
- On a narrow screen without a controller the line beside a folder's name is the longest that fits whole: "SD card, 23 files", "SD card", nothing. It never says the order there. With a controller, on wide screens and while marking it stays as it was.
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
