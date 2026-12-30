# Status

Up to date on 30 December 2026. How we work is in `CLAUDE.md`; what each version changed is in `CHANGELOG.md`.

**Newest test version: 0.3.0-rc5** (`f6cce9e`), kit 39 (`243a43c`). Everything of 0.3.0 is on `firelight-kit` and `release-0.3.0`. There is no full release.

## List for the next version

Paul adds to it until he says "start". **It waits for kit 40** (Paul's decision): no rc before that kit is there.

**Rows that Hearth sets** (theme, accent colour, sound volume; button layout and the two rows after it) don't follow the guide yet. Each point gets a test or a picture:

1. On a locked row A does nothing, and "A Select" leaves the bar. It comes back on the next row that can be changed. A tap with the finger may still say that Hearth sets this.
2. The locked accent colours can be selected too, like every row of a list. The one with the focus is at full strength, the others stay at 60 %, and A does nothing there. The heading stays "Accent colour · Set in Hearth" with the lock.
3. "About this setting" says why the row is locked and where to change it, for example: "Set in Hearth: Match Hearth is on, so the theme comes from Hearth. Turn Match Hearth off on the Hearth page to choose here."

**Empty and error pages** (Paul's decision; comes with kit 40): each shows an icon that fits it, else the app's logo, never a coal and never the logo without its flame. The kit's new part `FireDimIcon` draws the icon, as large and as dim as the logo; none of our own. The pages use `Nothing` in `ui/Common.kt`, the video `ui/MediaScreens.kt`. `docs/checklist.md`, point 15, changes with it, and the report names each page.

4. The trash can (`trash`): "The trash is empty". The film (`video`): "This video can't be played".
5. The folder (`folder`): "Nothing in here" in a folder and when picking files, "No folders in here". The archive (`archive`): "This archive can't be opened". The lock (`lock`): "It has a password". The storage (`save`, as storages have when copying): "This storage is not there".
6. "Nothing left here" (Free up space) takes the icon of the row it was opened from: `copy`, `app` or `biggest`.
7. The logo: "Woodpile can't see your files yet" (the whole app waits there), "Looking inside…" (loading), and the two pages of the search, which the kit draws itself.
8. The coal stays where it means off, missing or still to come, and in the short message at the bottom when something failed.

**Long names:** with kit 40 the title above a picture or a video is cut in the middle, so its ending stays. Look at it with a long name.

## Open

- **Watch only:** on 29 December the tests on the newest Android stood still once, without a reason found. It never came back; if it does, the log says which test it was (`tools/on-android.sh`).
- **Known limits,** in the readme: "solid" RAR 4 archives can't be unpacked (libarchive can't), and with a wrong password some 7z archives look damaged.

## Only Paul can try

He hasn't said yet which of these he has tried.

- Copy and move to a real SD card, also many files, and pull the card out during a copy. The search on that card.
- Videos in several formats, one the device can't play by itself, subtitles, and music with the screen off.
- Android's own parts: "Open with", installing an APK, a long copy in the background.
- Match Hearth with the real Hearth. L1 as Shift, and R1 and L1 between keys and results in the search.
- The green icon, the splash after "Run the setup again", and an update from one test version to the next.
- The setup on a real phone held upright.

## Paul's decisions that stand nowhere else

- One app for files and media, not two. It opens media from their folders and is no library by artist or cover.
- The names, the 30 days in the trash, and the green icon, an exception to the guide's warm colours.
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
