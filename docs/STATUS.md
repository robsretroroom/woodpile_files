# Status

Up to date on 1 January 2027. How we work is in `CLAUDE.md`; what each version changed is in `CHANGELOG.md`.

**Newest test version: 0.3.0-rc12** (`0a5716e`), kit 43 (`e81ab4d`). Everything of 0.3.0 is on `firelight-kit` and `release-0.3.0`. There is no full release. The guide chat has checked rc12 and found nothing to correct. `docs/GUIDE-CHECK.md` stays until its big check of all seven apps is done.

## List for the next version

Paul adds to it until he says "start".

- **After the big check** (Paul's decisions of 1 January; the numbers, words and pictures stand in the kit's repo, `mockups/README.md` on `main`). Its table counts before the pictures, because it has his later answers; where a picture and the guide differ, the guide counts. The words are meant exactly.
  - **2,** waits for kit 44: the kit has one function that darkens an app's own accent on Light; Woodpile calls it once. Hearth's accent comes here by its name, not as a colour (`App.accent`), so it goes through the same function. Small text in the accent gets a contrast of 4.5 to 1.
  - **19,** waits for kit 44: one second line for each shared setting, from the kit.
  - **21,** the chime is for news. Only messages and sounds change, nothing about copying, moving or deleting itself:
    - New here: it also sounds for the answer to "Check for updates" and, once, when a download is finished.
    - Other messages: with an ember or a coal they chime in place of the sound of the press, never both. Without one they are silent right after a press ("Hearth sets this", "Mark something first") and chime when they come later by themselves or after a search.
    - A new version found by itself behind a window, a video, the setup or the tour is told as soon as that is over. It only counts as told once it was really on the screen.
    - The chime plays only while Woodpile is on the screen, never over a game or another app. A message or a question that comes meanwhile waits, and comes with its chime once when the player is back; of several messages only the newest. The notification about a running copy stays as it is.
    - Tests: a copy that finishes, one that fails and one that asks, each while Woodpile is away.
  - **22,** waits for kit 44: a preview of the theme in "Look and sound", in the place of "About this setting". Where there is no panel, there is no preview.
  - Woodpile's tiles stay 14 apart: nothing changes.
- **With kit 44** (planned, not built; wait for Paul's message):
  - The Start menu and the menu on X become the same blurred glass, 82% solid, and fully solid on AMOLED. Today the page's words shine faintly through the Start menu.
  - A tap on a row that Hearth locks says "Hearth sets this".
  - `tabsPlace` in `ui/Common.kt` goes out once the kit does both of its jobs: the open tab stays whole when the row gets narrower, and the first and the last tab go to the very end of the row (the kit stops 5 before it).
- **The screen tests get quicker or are split, before anything else is added.** They took up to 22 minutes on GitHub for rc12 and stop at 25. No test may be dropped for it, and the limit doesn't just go up.

## Open

- **Our own choices in rc10, unless Paul says otherwise:** on 4:3 and square the tile of the folder opened last lists one or two of the newest files while the tour's first card shows, not three. Where 12 from the screen's edge is too much, the tour's card goes to 4; on the smallest 16:9 screen it can be 360 wide. A storage itself has no place to name, so there the line is only the number.
- **Seen in rc12's pictures, for Paul to decide:** in the question windows the hint says "B Back" while the button says "Cancel" or "Not now"; the window for a value says "B Cancel". On a square screen "B Stop marking" drops out of the trash's hints; B still does it.
- **An idea, not measured:** on square the first screen's search button goes while a job runs. That was decided before the sign could say only "45%"; now there may be room for it. Paul has said it stays as it is.
- **Changed in rc12, in no list:** files deleted in the same moment stand in the trash by name. Before, their order was random.
- **For whoever runs the tests:** a full run on GitHub takes up to 22 minutes (`CLAUDE.md` still says 5), and `tools/check.sh` waits only 10: start it again until it says "completed". `[only CutTest]` in a commit message looks for cut words alone, in about 4 minutes; `TitleTest` does it for titles beside a running job. Both take their pages, states, menus and windows from `Everything.kt`: a new page has to be added there by hand, or neither sees it. `FitTest` notices a new window.
- **Known, not a fault:** in Fontconfig's licence a few parts are comments of source code, with a star before each line. They keep their lines, because joining them would put stars into the sentences.
- **Our reading of kit 41, unless Paul says otherwise:** marked files have no main action, so none of their four buttons has it.
- **Watch only:** on 29 December the tests on the newest Android stood still once, without a reason found. It never came back; if it does, the log says which test it was (`tools/on-android.sh`).
- **Known limits,** in the readme: "solid" RAR 4 archives can't be unpacked (libarchive can't), and with a wrong password some 7z archives look damaged.

## Only Paul can try

He hasn't said yet which of these he has tried.

- Copy and move to a real SD card, also many files, and pull the card out during a copy. The search on that card.
- Videos in several formats, one the device can't play by itself, subtitles, and music with the screen off.
- Android's own parts: "Open with", installing an APK, a long copy in the background.
- A real update: the backup in the Hearth folder, and the question while its SD card is out. It can be tried now, from rc6 or newer to the newest, because the installed version makes the backup.
- Closing with the real back gesture, and a file opened from another app: does one step back lead there? From rc12 on also with the round arrow.
- An update from rc12 on: does it go on by itself after "Install apps" is allowed?
- The page for a name or a password on a real square screen.
- The sound and the feel of the window for the volume, and winding inside a song with a controller.
- Match Hearth with the real Hearth. L1 as Shift, and R1 and L1 between keys and results in the search.
- The green icon, the splash after "Run the setup again", and an update from one test version to the next.
- The setup on a real phone held upright, by touch and with a controller. The top beside a real camera, also with a window open. The large buttons at the bottom of the pages, and the hints with a finger.

## Paul's decisions that stand nowhere else

- **How he wants it checked:** every page, menu and window to the end first, in 16:9, 4:3, square and on a phone upright and sideways, with large letters, by finger and with a controller (`CutTest`). If words are cut, something overlaps or starts to scroll that didn't before, stop once and show him all of it together: one picture, one list, a proposal for each. Don't correct it alone.
- The page for free space is called "Space" everywhere; its tabs name the storage, and TalkBack reads both. The sign of a job says "Copying 45%" where the whole title fits beside it, else only "45%", measured with "100%". In the search field "Search everywhere" becomes "Search" where it doesn't fit; the button under an empty search becomes "Everywhere", as the guide says. "Space" and the short "Search" are his decisions; the guide has no rule about them.
- On a square screen: a title too long even beside "45%" takes the kit's smaller size (`titleSize`), but the name of an open file is cut in the middle; the page for a password is called "Password" or "Wrong password"; the first screen's round search button goes while a job runs, and Y and the Start menu search there too; with a controller the bar has no room for "Mark" and "Back" beside the button for the view. Where not even "Search" fits beside a folder's name, the search field shows only its icon. On 4:3 and square "newest first" goes where the time needs the room, and by finger on square the size of what is marked.
- The open tab is always whole, also beside a running job. Over a video the long words stand where all of them fit, else "Subtitles" and "Sound". Both are decided by the room, never by the shape.
- On the page for a name or a password "Done" stands above "Cancel", both as wide as the field, where they don't fit beside each other; the switch says "Show it" where "Show the password" doesn't fit.
- In the field for a new folder the hint is "Name" where "Name of the folder" doesn't fit. On the page for a name or a password the field is no stop for the D-pad, because the keys write into it; on square, right from the lowest keys leads to "Done", which stands where "Cancel" was.
- While the confirm button is learned nothing has the focus; "Cancel" is for a finger, and Start cancels.
- The closing message in the setup stays 12 above the large buttons. It may lie over the step's text or a card for its 3 seconds; that is no overlap. It never covers the buttons (the newest guide says so).
- Every button of a window is quiet or has the accent, never glass and never red; "Cancel" alone, while the confirm button is learned, is quiet too.
- The round arrow on a file from another app leads back to that app, as B does.
- With a controller a folder on a narrow screen has no dots, no row "New folder, Newest first" and no Trash and Settings in the header; the button for the view stands at the left of the bar. The four buttons for marked files stay.
- The Start menu: Settings, a running job, View, Sort by, Home, New folder, Search here, Free up space, Trash.
- The new finger buttons are only there on a narrow screen without a controller: "View" at the right of a folder's header, not while marking; the three dots at the right of "All" while marking; three dots on every row of an archive, not while marking; "Unpack 2 marked" in place of "Unpack all", without "Add files". Holding works everywhere, also with A: the folder opened last, a storage and a pinned folder open the menu of X.
- The tour's frame never lies over the hints, unless the card explains something in that bar. After the tour the page and the focus are where they were.
- "About this setting" is 244 wide and its letters never get smaller; a text that doesn't fit is shortened, and he sees old and new.
- The first press for closing asks, the second leaves with `moveTaskToBack`, never `finish`.
- The tour's light ends where the page begins, once the page has scrolled. "Trash" is left out only under a card of the tour whose hints need its place, never under the last card and never outside the tour.
- On a narrow screen without a controller the line beside a folder's name is the longest that fits whole: "SD card, 23 files", "SD card", nothing. It never says the order there. With a controller it may say the order, where that fits.
- One app for files and media, not two. It opens media from their folders and is no library by artist or cover.
- The names, the 30 days in the trash, and the green icon, an exception to the guide's warm colours.
- The backup before an update is also made when "Weekly backup" is off. Without a Hearth folder, or when it is gone, Woodpile asks at every update.
- Empty and error pages show an icon that fits, else the logo, never a coal. "Woodpile can't see your files yet" keeps the logo.
- Settings pages Files, Player and Hearth before the shared three; Match Hearth starts switched off; "Restore a backup" belongs in the setup's step Files.
- In the setup only "Next" and the last step's "Open my files" (without access to files "Open Woodpile") have the accent; "Skip" is a glass button. Windows in the setup show no hints. "Confirm button" is a card when it stands alone and a row below Hearth's rows; the other apps follow it.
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
- **Google's check of developers from 2027 on** concerns all seven apps. Paul decides about it before the full versions.
- **For all apps together,** such as Android's text size or the branch's new name: the kit's own `docs/STATUS.md`. Woodpile ignores Android's text size today (`ui/Root.kt`).
