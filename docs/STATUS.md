# Status

Up to date on 2 January 2027. How we work is in `CLAUDE.md`; what each version changed is in `CHANGELOG.md`.

**Newest test version: 0.3.0-rc31** (`40766fc`), kit alpha (`283e6b6`), released as a pre-release on 1 January 2027. Everything of 0.3.0 is on `firelight-kit` and `release-0.3.0`. There is no full release. The guide chat has read its report and found nothing to correct.

## List for the next version

Paul adds to it until he says "start". It will be **0.3.0-rc32 with kit beta** (`19a7400`, 45 in the code). Everything about it stands in `rounds/rc32.md` on `main` of the kit's repo: read "For every app" and "Woodpile" there again at "start", because the page still changes. **Nothing of it is built.** The new switch goes into the backup, so **stop before the release and report.** For Woodpile, in short:

- **One sign for running work, the same in every app;** the kit's `FireWorkSign` was made from ours (the guide, "Work that is counted").
  - Work that is only counted, such as deleting, shows the sign beside the time too, with its words and its percentage. Today it has the thin line under the header (`Line` in `ui/Root.kt`, a job without `bar`).
  - The line stays only where a page itself is being read or searched and shows nothing yet.
  - Copying, moving, unpacking and packing stay as they are, and so do the window behind the sign and the shorter sign on narrow headers and on a phone.
  - Its letters get as large as in the other apps (`BODY` in place of `SMALL`). No title may lose more than today, else the sign is short there (`TitleTest`).
- **"See-through menus",** a switch below the theme, off at first. On, glass: `StartMenu`, `ItemMenu` with `OptionsMenu`, and `Choose`, but not "Restore" and not the three lists over a video. Every other window is solid, and everything is on AMOLED.
- **Closing with B:** both places of `device.leave()` in `App.kt` leave only when B is let go, and only when it went down in Woodpile.
- **The dimmed layer over the bar:** ours covers the whole screen already.
- **"Learn the confirm button"** gets the kit's name and second line (`FireSettingWords.LEARN`, `LEARN_SUB`).
- The settings' cards and the setup's first step on 4:3 and square change by the kit. Cards that grow with large letters don't show in Woodpile, which ignores Android's text size.
- If a file for copying, moving, deleting, the trash or backups has to change for the sign: stop before the release and report.

## Open

- **Asked on 2 January about rc32, wait for Paul's answers:**
  - "Kind of archive" and "Which letter is on that button?" open from a window with buttons. Only the newest window is drawn, so the still would show the one before, blurred. Proposal: both solid.
  - The menu of X over an open picture. Proposal: glass, because Woodpile draws the picture itself.
  - The button at the left of the bar shows dimmed behind a window; the page says it doesn't show through. Proposal: it goes while a window or the menu of X is open.
  - The sign: ours stays, so `LocalFireWork` isn't set, else there would be two. Counted work has it already, beside the line, and at once; the kit waits 0.3 seconds. Proposal: wait for counted work only.
  - Where the sign is short already, larger letters take about 4 more from the title. Proposal: the ember alone where a title would lose something by it.
  - A backup without the switch: the page says it leaves it off; ours leaves every missing setting as it is on the device. Proposal: as the others.
  - `SEE_THROUGH_ABOUT` names a quick menu, and Woodpile has none: for the guide chat.
  - The window for a name with Android's keyboard says "B Back" where hints show. Proposal: "B Cancel", as on the page with the keys.
- **Our own choices in rc10, unless Paul says otherwise:** on 4:3 and square the tile of the folder opened last lists one or two of the newest files while the tour's first card shows, not three. Where 12 from the screen's edge is too much, the tour's card goes to 4; on the smallest 16:9 screen it can be 360 wide. A storage itself has no place to name, so there the line is only the number.
- **An idea, not measured:** on square the first screen's search button goes while a job runs. That was decided before the sign could say only "45%"; now there may be room for it. Paul has said it stays as it is.
- **Changed in rc12, in no list:** files deleted in the same moment stand in the trash by name. Before, their order was random.
- **For whoever runs the tests:** `QuickClock` and `FreshFrames` (both are in the kit's `testing/` too) keep them quick: 3 minutes. On GitHub comparing the pictures takes 5 to 6 more; both have to stand in every test class that opens screens (`Shots` has them). Without `FreshFrames` each test waits for the sum of all before it. `CutTest` looks for cut words, `TitleTest` for titles beside a running job. Both take their pages, states, menus and windows from `Everything.kt`: a new page has to be added there by hand, or neither sees it. `FitTest` notices a new window.
- **An update that finishes loading while Woodpile isn't on the screen:** Android opens no installer from the background then, as before. The row offers the update again.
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
- From rc31 on: start a long copy, open a game, and come back after it is done: no sound over the game, then one chime and the message. The same with a file that is already there: the question waits.
- In rc31 only: the blurred glass of the Start menu and the menu of X on a real screen, on Light and Dark. It helps him decide about the switch.
- The sound and the feel of the window for the volume, and winding inside a song with a controller.
- Match Hearth with the real Hearth. L1 as Shift, and R1 and L1 between keys and results in the search.
- The green icon, the splash after "Run the setup again", and an update from one test version to the next.
- The setup on a real phone held upright, by touch and with a controller. The top beside a real camera, also with a window open. The large buttons at the bottom of the pages, and the hints with a finger.

## Paul's decisions that stand nowhere else

- **How he wants it checked:** every page, menu and window to the end first, in 16:9, 4:3, square and on a phone upright and sideways, with large letters, by finger and with a controller (`CutTest`). If words are cut, something overlaps or starts to scroll that didn't before, stop once and show him all of it together: one picture, one list, a proposal for each. Don't correct it alone.
- On a square screen the trash has no room for the hint "B Stop marking", and it stays that way. Woodpile's tiles stay 14 apart.
- On a row that Hearth sets, A does nothing, without a sound and without a hint. Only a tap says "Hearth sets this. See Settings, Hearth".
- The chime is for news, and never plays while Woodpile isn't on the screen. Of several messages that come meanwhile only the newest waits; a question of a copy always waits for its answer.
- In question windows the hint stays "B Back", also where the button says "Cancel" or "Not now", as the guide says and all the other apps do. "B Cancel" stands only where B brings an old value or text back.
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
