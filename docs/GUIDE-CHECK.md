# Woodpile against the guide

Checked on 31 December 2026: Woodpile 0.3.0-rc11 (`bcc7959`, kit 42) against the newest `FIRELIGHT.md` on `main` of the kit (`836da9d`). Nothing in the app was changed for it.

- I read all of the guide and the code of every screen, and looked at all 170 pictures in `docs/firelight-pictures/`.
- **Wide** means 640 units or more: 16:9 and phones held sideways. **Narrow** means phones held upright, 4:3 and square.
- Pictures are named without `.png`. Code is under `app/src/main/kotlin/app/hearth/woodpile/`, mostly in `ui/`.
- “Paul decided it” stands only where I found it in this chat, `CLAUDE.md` or `docs/STATUS.md`. A decision “in docs/STATUS.md since” a day may be older than that day.
- “Don't know” means that no reason is written down anywhere I could find.
- “Don't know for certain … Probably” means that I made it so, but wrote no reason down; what follows is my guess.
- “Read in the code” means that nobody has seen it happen yet.

| Part | Points |
|---|---|
| A. Different on purpose | 19 |
| B. Still to correct | 63 |
| C. Unclear in the guide | 21 |
| D. Not checked | 32 |

## A. Different on purpose

It differs, and there is a reason for it.

### A1. “Trash” is left out under some cards of the tour

- **Screen:** First screen in the tour; 4:3 and square; with a controller
- **Guide:** Screen layout: the app's own button stands at the left of the bar.
- **Now:** Under a card whose hints need its place, “Trash” isn't drawn. In practice that is card 4. It always shows under the last card and outside the tour.
- **Why:** Paul decided it in this chat, 31 Dec 2026. Without it “A Next” stood on top of “Trash”.
- **Picture:** tour_4_11 (left out), tour_5_11 (there)
- **Code:** HomeScreen.trashGives
- **Suggestion:** Keep. Add it to the guide for the other apps.

### A2. The tour's light ends where the page begins

- **Screen:** First screen in the tour, once the page has scrolled; seen on 4:3 and square; touch and controller
- **Guide:** Screens, Tours: the hole takes the whole element, 12 larger on every side.
- **Now:** At the top the light stops at the lower edge of the header, so the 12 are missing there.
- **Why:** Paul decided it in this chat, 31 Dec 2026. That it counts only on a page that has scrolled is my own decision: on a page at its beginning nothing of the header can shine.
- **Picture:** tour_1_43, tour_2_43
- **Code:** Tour.place and Plan.top, Tour.kt
- **Suggestion:** Keep. Change the guide: the light never reaches into the header.

### A3. The page scrolls for the tour, and the card goes where there is room

- **Screen:** First screen in the tour; every shape; touch and controller
- **Guide:** Screens, Tours: “a solid card beside the item”.
- **Now:** The page scrolls first. Then the card stands beside, above or below what it explains, never on it. With many pinned folders the frame goes round as many rows as fit.
- **Why:** Paul reported the covered folders for rc10. How it is solved is my own decision: beside alone doesn't fit on small screens.
- **Picture:** tour_1_43, tour_2_11, tour_2
- **Code:** Tour.plan, Tour.place, Tour.ways
- **Suggestion:** Keep. Change the guide to “beside, above or below”.

### A4. The tour's card is sometimes nearer to the edge or narrower

- **Screen:** First screen in the tour; the smallest 16:9, 4:3 and square; mostly with a controller
- **Guide:** Screens, Tours: the card is 400 wide. Screen layout: 12 from the edges.
- **Now:** Where 12 is too much, the card stands 4 from the edge. If it still doesn't fit, it is 360 wide.
- **Why:** My own decision: nothing else fits there without covering what the card explains. It is in docs/STATUS.md under “Our own choices in rc10”.
- **Picture:** tour_4_11; no picture of the 360
- **Code:** Tour.plan (edges 12 and 4; widths 400 and 360)
- **Suggestion:** Keep.

### A5. The first card of the tour shows fewer new files

- **Screen:** First screen in the tour; 4:3 and square; with a controller
- **Guide:** Screens, Home and lists: as the app has them. The tile normally shows three new files.
- **Now:** While card 1 shows, the tile has only one or two of them. Afterwards there are three again.
- **Why:** My own decision: the tile and the card don't fit under each other otherwise. It is in docs/STATUS.md.
- **Picture:** tour_1_43
- **Code:** HomeScreen.newest, Tour.ways (step 0)
- **Suggestion:** Keep.

### A6. The line beside a folder's name gets shorter, and never says the order

- **Screen:** A folder; narrow, mostly a phone held upright; by touch
- **Guide:** Screens, Settings: a word beside the title is left out when it doesn't fit whole (`FireScreenTitle`).
- **Now:** The longest that fits whole: “SD card, 23 files”, then “SD card”, then nothing. The order stands on its button below.
- **Why:** Paul decided it in this chat, 31 Dec 2026. That a storage itself shows only its number (“2 folders”) is my own decision: there is no place to name.
- **Picture:** folder_phone, pictures_phone, folder_phone_song
- **Code:** FolderScreen.longest
- **Suggestion:** Keep.

### A7. The tiles of the first screen give up to 12 of their height

- **Screen:** First screen; wide, such as 1920 × 1080 and a phone held sideways; touch and controller
- **Guide:** The same everywhere, 5: a list scrolls only when it has to.
- **Now:** The row of tiles is 272 high. If the page is too long by 12 or less, the row gives that up, so nothing scrolls by a few pixels.
- **Why:** Paul decided it in this chat, 31 Dec 2026 (he reported the small scroll and said “start” to the proposal).
- **Picture:** home_pin_1080
- **Code:** HomeScreen.tiles
- **Suggestion:** Keep.

### A8. Settings pages Files, Player and Hearth

- **Screen:** Settings; every shape; touch and controller
- **Guide:** Screens, Settings: which pages, ask Paul.
- **Now:** Files, Player and Hearth, then the shared three.
- **Why:** Paul decided it (in docs/STATUS.md since 30 Dec 2026).
- **Picture:** settings, settings_phone
- **Code:** App.settingsPages, SettingsScreens.kt
- **Suggestion:** Keep. The guide could list them beside the other apps' pages.

### A9. None of the four buttons for marked files has the accent

- **Screen:** A folder with marked files; narrow; touch and controller
- **Guide:** Screen layout, action buttons: the main action stands at the right, in the accent.
- **Now:** Copy, Move, Share and Delete all look the same, in glass.
- **Why:** My own decision: marked files have no main action, and Delete stands at the right. It is in docs/STATUS.md as our reading of kit 41.
- **Picture:** folder_phone_marked
- **Code:** FolderScreen.Phone (`wide`), BigKey
- **Suggestion:** Keep. Say it in the guide.

### A10. The round arrow and B do different things on a file from another app

- **Screen:** Picture, video or archive that another app opened; every shape; touch and controller
- **Guide:** Shared parts, Closing an app: the first press goes back to that app. The arrow isn't named.
- **Now:** B and Android's back lead to the other app. The round arrow leads into Woodpile.
- **Why:** My own decision: it is in docs/STATUS.md as our reading of kit 42.
- **Picture:** no picture
- **Code:** App.goBack, App.openFor
- **Suggestion:** Keep, or decide it once for all apps: the arrow could also go back to that app.

### A11. The backup before an update doesn't care about “Weekly backup”

- **Screen:** Settings, System, update; every shape; touch and controller
- **Guide:** Shared parts, A backup before every update: by the rules of the weekly one.
- **Now:** It is also made when “Weekly backup” is off. When there was a Hearth folder once and it is gone, Woodpile asks at every update.
- **Why:** Paul decided it (in docs/STATUS.md since 30 Dec 2026).
- **Picture:** update_no_backup (the question)
- **Code:** Backups.beforeUpdate
- **Suggestion:** Keep. Say it in the guide for all apps.

### A12. Pictures and videos always have the Dark look, on black

- **Screen:** Picture and video; every shape; touch and controller
- **Guide:** Colours, type and logos: no colour is written into a screen; Light and AMOLED count everywhere.
- **Now:** On Light too, the words and buttons over a picture are those of Dark. The background is plain black, with black shades at the top and bottom.
- **Why:** My own decision: they stand on the picture, not on the app, as the comment in the code says.
- **Picture:** video_light, viewer
- **Code:** App.overPal, topShade, lowShade in MediaScreens.kt
- **Suggestion:** Keep. Change the guide: a full-screen picture or video is an exception.

### A13. No blurred artwork and no “Background blur”

- **Screen:** Every page
- **Guide:** Surfaces, Background: artwork is blurred, with a slider “Background blur”.
- **Now:** The background is always the plain warm room. The value that Hearth hands over isn't used.
- **Why:** Don't know for certain, no reason is written down. Probably: Woodpile has no artwork to show there.
- **Picture:** home
- **Code:** Root (FireBackdrop without a picture), HearthLink.kt
- **Suggestion:** Keep. Name Woodpile as the exception in the guide.

### A14. The icon is green

- **Screen:** App icon
- **Guide:** The idea: warm colours. Screens, App icons: Woodpile green `#2C8025`.
- **Now:** Green, as the list in the guide says. It differs only from the idea of warm colours.
- **Why:** Paul decided it (in docs/STATUS.md since 30 Dec 2026).
- **Picture:** no picture
- **Code:** the launcher icon in app/src/main/res
- **Suggestion:** Keep.

### A15. Empty pages without file access keep the logo

- **Screen:** First screen without file access; every shape
- **Guide:** Shared parts, Empty screens: an icon that fits, else the logo.
- **Now:** “Woodpile can't see your files yet” shows the logo, not a lock or a folder.
- **Why:** Paul decided it (in docs/STATUS.md since 30 Dec 2026).
- **Picture:** home_no_access
- **Code:** HomeScreen.Draw (`closed`)
- **Suggestion:** Keep.

### A16. The search has its own words and a button for the place

- **Screen:** Search; every shape; touch and controller
- **Guide:** Shared parts, Search: Woodpile keeps its button for the place and its own words.
- **Now:** “Search your files”, “Type a name”, “Results show up here”, and the button “Everywhere” or the folder's name.
- **Why:** Don't know who decided it first. The guide allows it by name.
- **Picture:** search, search_empty, search_phone
- **Code:** SearchScreen.empty, SearchScreen.Where
- **Suggestion:** Keep.

### A17. What is not in 0.3.0

- **Screen:** The whole app
- **Guide:** The guide doesn't ask for it.
- **Now:** No files on a network or in a cloud, no editing of texts and pictures, no hiding behind a password.
- **Why:** Paul decided it (in docs/STATUS.md since 30 Dec 2026).
- **Picture:** no picture
- **Code:** nothing in the code
- **Suggestion:** Keep.

### A18. Android's text size changes nothing

- **Screen:** The whole app
- **Guide:** Further decisions, Text size: Hearth, Cauldron and Wildfire ignore it, Ember and Skewer follow it up to 1.3. Woodpile isn't named.
- **Now:** Woodpile sizes its text by the screen and ignores Android's setting.
- **Why:** My own decision: the same as Hearth, whose scale it uses.
- **Picture:** no picture
- **Code:** Root (Density with font scale 1), Root.kt
- **Suggestion:** Keep. Add Woodpile to the guide's list.

### A19. The message for closing may lie over the setup's step

- **Screen:** Setup, first step; every shape
- **Guide:** Screens, Setup: 12 above the large buttons; it may lie over the step's text or a card.
- **Now:** The same. It is here only because Paul once decided it as an exception.
- **Why:** Paul decided it (in docs/STATUS.md since 31 Dec 2026). The newest guide says the same now, so it no longer differs.
- **Picture:** setup_closing, setup_closing_phone
- **Code:** under() in Root.kt
- **Suggestion:** Keep. Nothing to do.

## B. Still to correct

It differs without a good reason, or it is a fault. The list for the next version in `docs/STATUS.md` is empty, so nothing comes from there.

### B1. No time and no battery in a folder on 4:3 and square

- **Screen:** A folder, list and pictures; 4:3 and square; with a controller, and by touch
- **Guide:** Further decisions, Phones keep clear of the camera: on 4:3 and square screens the time and the battery stand in the header.
- **Now:** The header has only the arrow, the name and the line beside it.
- **Why:** Don't know. I think it was forgotten when the narrow header was made.
- **Picture:** folder_43, menu_folder_43, menu_folder_11
- **Code:** FolderScreen.Phone (its FireHeader has no Clock())
- **Suggestion:** Change it: add the clock. The line beside the name then gets shorter by itself.

### B2. A running copy can't be seen in a folder on narrow screens

- **Screen:** A folder while something is copied; phone, 4:3 and square; touch and controller
- **Guide:** Embers: work that goes on shows an ember. Shared parts, A download looks the same: “Stop” is always beside a copy.
- **Now:** The small sign “Copying 45%” is part of the clock, so it is missing where the clock is missing. Without a controller the window with “Stop” can only be opened again from another page, such as the first screen.
- **Why:** Don't know. It follows from B1.
- **Picture:** no picture (job_behind shows the first screen)
- **Code:** Clock and JobSign in Common.kt; FolderScreen.Phone
- **Suggestion:** Change it together with B1.

### B3. No time and no battery over a picture or a video

- **Screen:** Picture and video; wide, 4:3 and square; touch and controller
- **Guide:** Screen layout, 1: clock and battery at the right of every header.
- **Now:** The code draws them only when a picture test gives a fixed time. On a real device I expect none. Read in the code, not tried.
- **Why:** A fault of mine: the pictures show a clock that the app itself doesn't.
- **Picture:** viewer, video (both misleading here)
- **Code:** ViewerScreen.Draw and VideoScreen.Draw, MediaScreens.kt (`LocalClock.current` without `now()`)
- **Suggestion:** Change it: use the same clock as every page.

### B4. “Delete for good” and “Empty” are red

- **Screen:** The questions in the trash; every shape; touch and controller
- **Guide:** Colours, type and logos, Red: only for switching the device off. Deleting keeps the normal colours.
- **Now:** The button is red.
- **Why:** Don't know. It has been so since 29 Dec 2026, the first code of the screens.
- **Picture:** no picture
- **Code:** TrashScreen.emptyAsk (`danger = true`), Question.Draw (FireButtonStyle.Danger)
- **Suggestion:** Change it. The focus on Cancel already protects.

### B5. Glass buttons in windows

- **Screen:** Learning the confirm button, a name that is taken, a running job, “That didn't work”, the slider; every shape
- **Guide:** Shared parts, Dialogs: on a window no button has the glass look. The main one has the accent, every other one is quiet, also alone.
- **Now:** Glass: “Cancel” while learning; “Skip”, “Replace” and “Keep both”; “Stop” and “Hide”; “OK”; “Done”.
- **Why:** “Cancel” while learning: Paul decided to leave it as glass until he decides for all apps (in docs/STATUS.md since 31 Dec 2026). The others: don't know, I had not listed them. The rule in the guide is newer than kit 42.
- **Picture:** setup_learn, setup_1b, taken_name, taken_name_phone, job, troubles, slider
- **Code:** LearnWindow, SliderWindow (SettingsScreens.kt); ClashQuestion, JobWindow, Troubles, Question (Windows.kt)
- **Suggestion:** Change it: “Done” and “Keep both” in the accent, all others quiet. For “Cancel” this ends the note in docs/STATUS.md, so Paul says yes first. Add the guide's test.

### B6. The slider can't be cancelled

- **Screen:** Settings, Look and sound, Sound volume; every shape; touch and controller
- **Guide:** Sounds, The slider: Cancel brings the old value back. Shared parts, Dialogs: B always cancels.
- **Now:** There is only “Done”. B closes the window and keeps the new value. The bar shows only “A Done”.
- **Why:** Don't know.
- **Picture:** slider
- **Code:** SliderWindow, SettingsScreens.kt
- **Suggestion:** Change it: Cancel and Done, B brings the old value back, hints “A Done” and “B Cancel”.

### B7. Restoring a backup asks nothing

- **Screen:** Settings, System, Restore; every shape; touch and controller
- **Guide:** Screens: what throws away what the player did asks first or can be taken back.
- **Now:** Choosing a day in the list replaces the settings and pinned folders at once.
- **Why:** Don't know.
- **Picture:** no picture
- **Code:** App.settingsPages (row “restore”), Backups.restore
- **Suggestion:** Change it: ask first, with the focus on Cancel. It touches restoring, so I report before a release.

### B8. The rows under “Access” go straight to Android

- **Screen:** Settings, System, Access; every shape; touch and controller
- **Guide:** Shared parts, Permissions: first our own window says why (Not now, Continue). After a no the setting shows a coal and “Allow in Android settings”.
- **Now:** A opens Android's page at once. The value says “Allowed” or “Not allowed”, without an ember or a coal.
- **Why:** Don't know. Only installing an APK has the window.
- **Picture:** no picture
- **Code:** App.settingsPages (rows “access”, “notes”, “install”)
- **Suggestion:** Change it.

### B9. “Check for updates” opens the window by itself

- **Screen:** Settings, System, Updates; every shape; touch and controller
- **Guide:** Shared parts, Update: when there is a new version, the row says so with a lit ember. A then opens the window.
- **Now:** After the check the window opens at once when there is something new.
- **Why:** Don't know for certain, no reason is written down. Probably: it saves one press. The guide's order is clear, so it is no good reason.
- **Picture:** update, update_row
- **Code:** Updates.check (`if (new && asked)`)
- **Suggestion:** Change it.

### B10. A second download can be started while one runs

- **Screen:** Settings, System, the update row during a download; every shape
- **Guide:** Shared parts, Update: the download runs in the row, and pressing it always gets an answer.
- **Now:** Pressing the row while it loads opens the window again, and “Update” starts another download into the same file. Read in the code, not tried. Android still refuses a file that isn't signed with Paul's key.
- **Why:** A fault of mine.
- **Picture:** no picture
- **Code:** App.settingsPages (row “update”), Updates.download
- **Suggestion:** Change it: while it loads, the row says so and nothing starts twice.

### B11. “Later” is read out as “Not now”

- **Screen:** The update window with TalkBack; every shape
- **Guide:** Further decisions, TalkBack: every button gets its spoken label. Shared parts, Update: Later and Update.
- **Now:** The button says “Later”, but its label for TalkBack is “Not now”.
- **Why:** A slip of mine.
- **Picture:** update
- **Code:** UpdateQuestion, Windows.kt
- **Suggestion:** Change it.

### B12. The crash report is a window

- **Screen:** The first start after a crash; every shape; touch and controller
- **Guide:** Shared parts, Crash: the error layout. “Continue” first, with the focus, then “Copy details”.
- **Now:** A window over the first screen, with “Copy details” at the left and “Continue” at the right.
- **Why:** Don't know for certain, no reason is written down. Probably: the first screen works again by then, so a window seemed enough.
- **Picture:** crash
- **Code:** CrashScreen
- **Suggestion:** Change it to FireStateScreen with the logo and the guide's order. Or change the guide for apps that show it at the next start.

### B13. Buttons that lead back sound like “forward”

- **Screen:** Every window, and the tour; every shape; touch and controller
- **Guide:** Sounds, A goes up, B goes down: Cancel, Close, Not now, Later and skipping the tour play `Back`, and so does removing or hiding something.
- **Now:** Pressing them with A or a finger plays `Select`: Cancel, Close, Not now, Later, Hide, OK, and “Skip tour”, by the button or with Start. Taking a mark away and unpinning don't play `Back` either.
- **Why:** Don't know. The rule was built only for the round arrow and B.
- **Picture:** no picture (sounds)
- **Code:** App.press, App.touch, Question.press, Tour.press, Tour.button
- **Suggestion:** Change it.

### B14. Some messages have no sound

- **Screen:** Messages at the bottom; every shape
- **Guide:** Sounds: `Notify` plays for the app's own messages.
- **Now:** A message without an ember is silent, such as “Still looking”, “Stopped” or “Mark something first”.
- **Why:** Don't know for certain, no reason is written down. Probably: they answer a press that has its own sound.
- **Picture:** home_message (one with an ember)
- **Code:** App.say (`ok != null`)
- **Suggestion:** Keep, but the guide should allow it. Else change it.

### B15. Hints on pages with nothing to open

- **Screen:** An empty folder, a storage that is out; every shape with hints
- **Guide:** Screen layout, 3: a hint is only there while its button does something. The same goes for an empty list.
- **Now:** An empty folder still says “A Open”, although A only presses a tab or the round arrow there. The storage that is out says “A Open”, although A presses “Look again”, and it offers “X Options”.
- **Why:** Don't know.
- **Picture:** folder_empty, folder_gone
- **Code:** FolderScreen.hints
- **Suggestion:** Change it.

### B16. “A Open” where A does something else

- **Screen:** A folder and the first screen, with the focus on a tab, the path, View, Search, “Pin a folder” and so on; every shape with hints
- **Guide:** Screen layout, 3: the word says what the button does there.
- **Now:** It always says “A Open” in a folder and on the first screen.
- **Why:** Don't know.
- **Picture:** folder_way, home_pin_1080
- **Code:** FolderScreen.hints, HomeScreen.hints
- **Suggestion:** Change it: “Select” on buttons.

### B17. “A Mark” also when it takes the mark away

- **Screen:** Marking in a folder, the trash, an archive, the results, copying; every shape with hints
- **Guide:** Screen layout, 3: the word says what the button does there (“Pick up”, then “Drop”).
- **Now:** The hint stays “Mark” on something that is marked.
- **Why:** Don't know.
- **Picture:** folder_marked, archive_marked, results, copy_some
- **Code:** FolderScreen.hints, TrashScreen.hints, ArchiveScreen.hints, ResultScreen.hints, TwoSides.hints
- **Suggestion:** Change it to “Unmark” there.

### B18. The hints of a picture don't fit what works

- **Screen:** Picture; every shape with hints
- **Guide:** Screen layout, 3: a hint is only there while its button does something.
- **Now:** “L1 R1 Previous, next” also stands there with a single picture. “L2 Zoom” also stands there when nothing is enlarged. A zooms or brings the bars back, but has no hint.
- **Why:** Don't know.
- **Picture:** viewer, viewer_plain
- **Code:** ViewerScreen.hints, ViewerScreen.button
- **Suggestion:** Change it.

### B19. “A Select” on rows that are only read

- **Screen:** Settings, “What plays the files” and “Hearth is not on this device”; every shape with hints
- **Guide:** Screen layout, 3: no hint on a line that is only read.
- **Now:** The hint stays, and A shows a message that there is nothing to change.
- **Why:** Don't know for certain, no reason is written down. Probably: every press gets an answer that way.
- **Picture:** settings_player, settings_hearth_none
- **Code:** SettingsPage.hints, App.settingsPages (rows “decoders”, “none”)
- **Suggestion:** Change it: no hint and no press.

### B20. “Delete” and “Space” stand there with an empty field

- **Screen:** The page for a name or a password with Woodpile's own keys; wide, 4:3, square, and upright with a controller
- **Guide:** Screen layout, 3: an empty field has no Delete, Space or Clear.
- **Now:** Both hints always show. In the search it is right.
- **Why:** Don't know.
- **Picture:** password_keys, rename_phone_keys
- **Code:** NameQuestion.hints
- **Suggestion:** Change it.

### B21. No hints while Android's keyboard is used

- **Screen:** A name, a password or the search opened by touch; upright with a controller connected
- **Guide:** Screen layout, 3: an open window shows its own hints. While a controller is in use the hints show.
- **Now:** The bar is empty for the window, and it is empty room for the search.
- **Why:** Don't know for certain, no reason is written down. Probably: Android's keyboard covers the bar most of the time.
- **Picture:** no picture
- **Code:** NameQuestion.hints, SearchScreen.hints
- **Suggestion:** Change it: at least “B Back”.

### B22. L1 and R1 switch folders, but nothing says so

- **Screen:** A folder; phone, 4:3 and square; with a controller
- **Guide:** Screen layout, 3: hints and L1/R1 keys show what works. The same everywhere, 6.
- **Now:** L1 and R1 go to the next pinned folder or storage. There are no tabs, no keys and no hint for it.
- **Why:** Don't know. The tour's card 3 names it.
- **Picture:** folder_43
- **Code:** FolderScreen.button, FolderScreen.hints
- **Suggestion:** Change it: a hint “L1 R1 Folder”, or tabs where they fit.

### B23. The button for the view is missing in the bar

- **Screen:** A folder; 4:3 and square, and a phone with a controller
- **Guide:** Screen layout, 3: the app's own button at the left; for Woodpile in a folder its view.
- **Now:** The bar has only hints. “View” stands in the Start menu only.
- **Why:** Don't know.
- **Picture:** folder_43
- **Code:** FolderScreen.Phone (`app.wideRow` only)
- **Suggestion:** Change it, or allow it in the guide where the hints need the whole bar.

### B24. Page buttons in a row of their own above the hints

- **Screen:** First screen and a folder, trash, results, archive; phone with a controller, folders also on 4:3 and square
- **Guide:** Screen layout, 3: the bar has the app's one button at the left and the hints at the right.
- **Now:** “New folder”, the order and the search, or “Pin a folder” and “Free up space”, stand in their own row above the hints. That row takes about 60 from the list.
- **Why:** My own decision, as a comment in the code says: both don't fit in one line there.
- **Picture:** home_phone_controller, folder_43
- **Code:** Frame in Common.kt (`!beside && bar`)
- **Suggestion:** Change the guide, or drop the row where the Start menu has the same.

### B25. The Trash and Settings buttons stay in the header with a controller

- **Screen:** First screen; phone held upright; with a controller
- **Guide:** Screen layout, 3: “Trash” is the button at the left of the bar. In the header it is for a phone without a controller.
- **Now:** Both round buttons stay in the header, also with a controller, where the Start menu has both too.
- **Why:** Don't know.
- **Picture:** home_phone_controller
- **Code:** HomeScreen.Draw (header), App.square
- **Suggestion:** Change it, together with the row above the hints.

### B26. File names keep the plain font with the focus in rows of two lines

- **Screen:** Folders on phones, 4:3 and square; trash, results and archives there; the trash and the results on wide screens too
- **Guide:** The same everywhere, 4: the row with the focus is in the serif.
- **Now:** Only rows of one line change to the serif. Rows of two lines keep the plain font.
- **Why:** Don't know for certain, no reason is written down. Probably: I left the two lines as they were when the one line got the serif. That is no good reason.
- **Picture:** folder_43, folder_phone, trash, results (against folder_song, copy_some)
- **Code:** FileRow in Common.kt (`serif = lit && !tall`)
- **Suggestion:** Change it. Results of the search stay plain, as the guide says.

### B27. The three dots stand there with a controller, and may take the focus unseen

- **Screen:** A folder; phone, 4:3 and square; with a controller
- **Guide:** Screen layout, On a phone without a controller: only there the “⋯” is needed. Focus: the item with the focus is always seen.
- **Now:** Every row has its dots, although X does the same. Going up from “Search” may put the focus on dots that show no focus. Reckoned from the code, not tried.
- **Why:** Don't know. In an archive it is right: dots only by touch, with a focus of their own.
- **Picture:** folder_43
- **Code:** FolderScreen.Rowss (`more:`), FolderScreen.exists, Focus.near
- **Suggestion:** Change it: use RowDots, only without a controller.

### B28. Empty and error pages don't have the shared layout

- **Screen:** Empty folder, trash, results and copy target; storage that is out; archive that can't be opened; every shape
- **Guide:** Shared parts, Empty screens and Errors: icon, title, sentence and the button right below, all in the middle (`FireStateScreen`).
- **Now:** A layout of my own inside the list's box: smaller title and words, and the button at the lower edge of the box. The button is dense, not `Grow`.
- **Why:** Don't know for certain, no reason is written down. Probably: the box of the list stays, so nothing jumps when a page becomes empty.
- **Picture:** trash_empty, folder_empty, folder_gone, archive_broken, results_empty, copy_empty
- **Code:** Nothing in Common.kt and its callers
- **Suggestion:** Change it to FireStateScreen.

### B29. The empty folder has no button that helps

- **Screen:** Empty folder; every shape; touch and controller
- **Guide:** Shared parts, Empty screens: one button that fixes it.
- **Now:** “Nothing in here”, “Options can make a new folder.” Without a controller nothing is called Options there; the button is “New folder”.
- **Why:** Don't know.
- **Picture:** folder_empty
- **Code:** FolderScreen.Rowss
- **Suggestion:** Change it: a button “New folder”, and a sentence that fits both.

### B30. Error pages miss a button or a word

- **Screen:** Storage that is out, broken archive, video that can't be played; every shape
- **Guide:** Shared parts, Errors: what to do, and the buttons Try again and Back.
- **Now:** The storage has only “Look again”. The archive has only “Back”, and for an unknown reason only “It didn't work.” The video has “Open with another app” and “Back”.
- **Why:** Don't know for certain, no reason is written down. Probably: trying a broken archive or video again changes nothing.
- **Picture:** folder_gone, archive_broken, video_trouble
- **Code:** FolderScreen.Rowss, ArchiveScreen.Draw, VideoScreen.Draw, why() in App.kt
- **Suggestion:** Change it: “Try again” and “Back” for the storage and the archive. Keep the video.

### B31. No loading line

- **Screen:** A large folder, counting space, searching, looking into an archive; every shape
- **Guide:** Shared parts, Loading: a 3 high accent line under the header. A whole page shows the logo with “Loading…”.
- **Now:** Only words: “Looking through your files…”, “Looking…”, “Looking inside…”. A folder that is being read shows nothing.
- **Why:** Don't know.
- **Picture:** no picture
- **Code:** SpaceScreen.Left, SpaceScreen.Right, SearchScreen.count, ArchiveScreen.Draw, FolderScreen.Rowss
- **Suggestion:** Change it: FireLoadingLine in all four.

### B32. “Try again” while an archive is still being read

- **Screen:** Archive, before its content is there; every shape
- **Guide:** Shared parts, Loading and Errors: “Try again” belongs to an error.
- **Now:** “Looking inside…” has a button “Try again” below it.
- **Why:** Don't know. The button is meant for after a password was refused.
- **Picture:** no picture
- **Code:** ArchiveScreen.Draw (id “again”)
- **Suggestion:** Change it: the button only when the password was not given.

### B33. The sign of a running job doesn't breathe

- **Screen:** Every header with a clock while something is copied; every shape
- **Guide:** Embers: an ember that breathes means “working on it” (`FireWorkEmber`).
- **Now:** A still, lit ember, which means “done” or “on”.
- **Why:** Don't know.
- **Picture:** job_behind
- **Code:** JobSign in Common.kt
- **Suggestion:** Change it.

### B34. Every job looks like a download

- **Screen:** The window of a running job: unpacking, packing, adding, deleting, putting back, opening a file; every shape
- **Guide:** Shared parts, Not downloads: jobs that are counted have the loading line under the header, except copying and moving.
- **Now:** All jobs have the same window with the percentage and the bar.
- **Why:** Don't know for certain, no reason is written down. Probably: unpacking and packing copy files too, and one window for all is simpler.
- **Picture:** job (copying)
- **Code:** App.run, JobWindow
- **Suggestion:** Change the guide for unpacking and packing. For deleting and putting back I would follow the guide.

### B35. The menu of X stands at the bottom right, not beside its item

- **Screen:** A folder, the search, results, a picture; every shape
- **Guide:** Shared parts, Long-press: a small card next to the item.
- **Now:** It always opens at the bottom right, wherever the item is. On a phone it covers the buttons of the page.
- **Why:** Don't know.
- **Picture:** options, camera_window_phone, folder_phone
- **Code:** OptionsMenu.Draw (Alignment.BottomEnd)
- **Suggestion:** Change it, or allow the fixed place in the guide: on a list it is easy to find.

### B36. X looks different on the first screen and in an archive

- **Screen:** First screen (a folder or a storage) and an archive; every shape
- **Guide:** The same everywhere, 2: one look for each element. Shared parts, Long-press: the small card with rows.
- **Now:** There X opens a large window in the middle, without icons.
- **Why:** Don't know.
- **Picture:** no picture
- **Code:** HomeScreen.options, ArchiveScreen.options (Choose)
- **Suggestion:** Change it: the same small menu as in a folder.

### B37. The rows of the X menu are drawn by hand

- **Screen:** The menu of X; every shape
- **Guide:** The Firelight kit: use its parts. Shared parts, Long-press: list rows (`FireRow`).
- **Now:** Rows of my own, 41 high, 35 on low screens.
- **Why:** My own decision, as a comment in the code says: nine entries don't fit with the kit's height.
- **Picture:** options, camera_window_phone
- **Code:** OptionsMenu.Draw, Entries
- **Suggestion:** Ask for a low row in the kit. Until then keep it.

### B38. The order of the Start menu in a folder

- **Screen:** Start menu in a folder; every shape with a controller
- **Guide:** Shared parts, Start menus: Settings, View, Sort by, then the others.
- **Now:** Settings, (a running job), Home, Search here, New folder, View, Sort by, Free up space, Trash.
- **Why:** Don't know for certain, no reason is written down. Probably: I read the guide's order as one for the game apps.
- **Picture:** menu_folder, menu_folder_43, menu_folder_phone
- **Code:** StartMenu.opts
- **Suggestion:** Change it: Settings, View, Sort by, then the rest. Say where a running job stands.

### B39. The Start menu covers the header, and doesn't show that more follows

- **Screen:** Start menu in a folder; 16:9, 4:3 and square; with a controller
- **Guide:** Shared parts, Start menus: it grows at most to the header. The same everywhere, 5: a soft fade where more follows.
- **Now:** The panel reaches over the header. “Free up space” and “Trash” are below “Sort by”, out of sight, with no part of them showing in the pictures.
- **Why:** Don't know.
- **Picture:** menu_folder, menu_folder_43, menu_folder_11
- **Code:** StartMenu.Draw, Entries
- **Suggestion:** Change it: end below the header, and let half a row show at the end.

### B40. “Free up space” opens only the first storage

- **Screen:** First screen (button and Start menu), Start menu in a folder; every shape
- **Guide:** The guide doesn't say it, but a button should lead where one is.
- **Now:** It always opens the first storage, also from a folder on the SD card. L1, R1 or the buttons switch then.
- **Why:** Don't know.
- **Picture:** home, menu_folder, space
- **Code:** HomeScreen.press, StartMenu.opts
- **Suggestion:** Change it: from a folder, open that folder's storage.

### B41. The choice of the storage

- **Screen:** Free up space; phone, 4:3 and square; touch and controller
- **Guide:** From the canvas to the code, Active tab: the open one is a quiet grey pill, cream only with the focus.
- **Now:** The chosen storage is a pill in the accent, like a main action. On wide screens nothing on the page shows that there is a second storage, only the hint.
- **Why:** Don't know.
- **Picture:** space_phone, space
- **Code:** SpaceScreen.Draw
- **Suggestion:** Change it: a tab row with L1 and R1 in every shape.

### B42. “Unpack all” has two looks

- **Screen:** Archive; wide against narrow
- **Guide:** The same everywhere, 2: one look for each element. Focus: a main button has the accent.
- **Now:** Glass in the panel on wide screens, the accent on phones, 4:3 and square.
- **Why:** Don't know.
- **Picture:** archive, archive_phone
- **Code:** ArchiveScreen.Draw (panel, `buttons`, `wide`)
- **Suggestion:** Change it: the accent everywhere.

### B43. How many are marked can't be seen in every list

- **Screen:** Archive and trash while marking; every shape
- **Guide:** The same everywhere, 2: one look for each element. A folder's header says “2 marked, 5.2 MB”.
- **Now:** The header keeps its line. In an archive only a phone's button says “Unpack 2 marked”.
- **Why:** Don't know.
- **Picture:** archive_marked, archive_phone_marked
- **Code:** ArchiveScreen.Draw, TrashScreen.Draw
- **Suggestion:** Change it: the number in the header, as in a folder.

### B44. By finger one thing can't be deleted for good

- **Screen:** Trash; phone by touch
- **Guide:** Screens: every action has another place in every form. Shared parts and Lessons from Hearth: past things have an X beside them.
- **Now:** A finger has “Put back” and “Empty the trash”. Deleting only one or only the marked ones for good works with X on a controller, or by touching a hint on a wide screen. “Empty the trash” empties everything, also while some are marked.
- **Why:** Don't know. ReachTest doesn't have this action, so it didn't notice.
- **Picture:** trash_phone
- **Code:** TrashScreen.press, TrashScreen.Draw
- **Suggestion:** Change it: while marking, “Delete 2 for good” in place of “Empty the trash”. It touches deleting, so I report before a release.

### B45. Y in the trash and in an archive never becomes “All”

- **Screen:** Trash and archive while marking; every shape with a controller
- **Guide:** The same everywhere, 2: one look and one way for each element.
- **Now:** In a folder Y is “All” while marking. In the trash it marks the one with the focus, in an archive too, and there the hint goes.
- **Why:** Don't know.
- **Picture:** archive_marked
- **Code:** TrashScreen.button, ArchiveScreen.button
- **Suggestion:** Change it: as in a folder.

### B46. Room at the sides is 20 or 12, not 16

- **Screen:** First screen (20) and all lists (12); phone, 4:3 and square
- **Guide:** Screen layout, 2: 28 from the sides, 16 on compact screens.
- **Now:** The header has 16, the tiles of the first screen 20, the boxes of the lists 12, the song on the first screen 12.
- **Why:** Don't know.
- **Picture:** home_phone, folder_phone, trash_phone, archive_phone
- **Code:** HomeScreen.Draw, FolderScreen.Phone, TrashScreen.Draw, ResultScreen.Draw, ArchiveScreen.Draw, PickFiles.Draw, TwoSides.Draw
- **Suggestion:** Change it to 16 everywhere.

### B47. Lists stand too close to the header and the bar

- **Screen:** Folder, archive, trash, results, copying; every shape
- **Guide:** Screen layout, 2: at least 12 below the header and above the bar. Focus: lists have at least 12 padding at the top and bottom.
- **Now:** The boxes begin right below the header or 6 below it, and end 6 above the bar. Inside, the first row has 6 to 8 above it. The picture grid has 4 above it.
- **Why:** Don't know for certain, no reason is written down. Probably: one more row fits on low screens that way.
- **Picture:** folder_43, archive, trash, pictures
- **Code:** FolderScreen.Draw, FolderScreen.Rowss, FolderScreen.Grid, TwoSides.Draw
- **Suggestion:** Change it, or allow it for lists with dense rows.

### B48. Tiles stand too close to each other

- **Screen:** First screen and pictures in a folder; every shape
- **Guide:** Focus, Grow: 24 between items that grow, and 12 to the header.
- **Now:** The storages and pinned folders have 12 to 14 between them, the rows 14 to 18, the pictures 12 to 14. The first screen begins 10 below the header.
- **Why:** Don't know for certain, no reason is written down. Probably: with 24 there is no room for three pinned folders beside two storages.
- **Picture:** home, home_phone, pictures
- **Code:** HomeScreen.Draw, FolderScreen.Grid
- **Suggestion:** Change the guide: 12 between small tiles, 24 between large ones. The glow (8) still fits.

### B49. The logo has two sizes in the header

- **Screen:** First screen and a folder; wide
- **Guide:** The Firelight kit, FireHeader: the kit's logo is 34.
- **Now:** 34 on the first screen, 30 in a folder.
- **Why:** Don't know for certain, no reason is written down. Probably: 30 leaves more room for the tabs.
- **Picture:** home, folder
- **Code:** FolderScreen.Draw (FireMark 30)
- **Suggestion:** Change it to 34.

### B50. The controller can't reach the round arrow over a picture or a video

- **Screen:** Picture (every shape) and video (wide); with a controller
- **Guide:** Screens, Settings: the round back button is a focus stop.
- **Now:** No focus goes there; B goes back. For a video on narrow screens the code has a name for that stop, but the arrow isn't connected to it.
- **Why:** Don't know.
- **Picture:** viewer, video, video_phone
- **Code:** ViewerScreen.Draw, VideoScreen.Draw, VideoScreen.exists
- **Suggestion:** Allow it in the guide for pictures. In a video make it a real stop, or take the name out.

### B51. A controller can't move inside a song

- **Screen:** The song beside the list, or above the bar; every shape
- **Guide:** Shared parts, Sliders: left and right change the value.
- **Now:** L2 and R2 change the song. The line of the song works only by touch.
- **Why:** Don't know.
- **Picture:** folder_song, folder_phone_song
- **Code:** SongPanel, SongStrip
- **Suggestion:** Change it: the line becomes a focus stop, left and right go 10 seconds.

### B52. The words about “Controller”

- **Screen:** Settings, Controls; every shape
- **Guide:** Screen layout, When hints show: below the row “Shows button hints or touch buttons”; the text in “About this setting” is given word for word.
- **Now:** Below the row stands “Noticed: …” with a controller, else nothing. The text is my own.
- **Why:** Don't know for certain, no reason is written down. Probably: it helps to see which controller was noticed.
- **Picture:** settings_controls
- **Code:** App.settingsPages (row “pad”)
- **Suggestion:** Change it to the guide's words.

### B53. A result's line is cut in the search

- **Screen:** Search; 4:3; with a controller
- **Guide:** Further decisions, Long names: cut with “…”.
- **Now:** “SD card › Download · 4.6 …”: the size is cut, although the place could be.
- **Why:** Don't know.
- **Picture:** search_43
- **Code:** SearchScreen.Results
- **Suggestion:** Change it: leave the size out when both don't fit.

### B54. Two kinds of text fields

- **Screen:** A name or a password with Android's keyboard; phone by touch
- **Guide:** The same everywhere, 2: a text field looks the same on every screen. Shared parts, Dialogs: solid.
- **Now:** A glass box of my own (corner 16) in the window. The search and the page with keys have the kit's look.
- **Why:** Don't know.
- **Picture:** rename_phone (against rename_phone_keys, search_phone)
- **Code:** NameQuestion.Draw, SearchScreen.Field
- **Suggestion:** Change it to the look of FireField.

### B55. The buttons for marked files are drawn by hand

- **Screen:** A folder with marked files; phone, 4:3 and square; with a controller
- **Guide:** The Firelight kit: use its parts.
- **Now:** Four buttons of my own, 58 high, with the icon above the word. By touch they are the kit's FireWideButton.
- **Why:** Don't know for certain, no reason is written down. Probably: four words don't fit beside their icons.
- **Picture:** no picture with a controller (folder_phone_marked is by touch)
- **Code:** BigKey in FolderScreen.kt
- **Suggestion:** Change it: the kit's button in both cases.

### B56. Small things for a finger

- **Screen:** The path above a list; wide; by touch
- **Guide:** Screen layout, 3: hint keys are 40, “a comfortable finger target”.
- **Now:** The path's row is 26 high, so each part of it is a small target.
- **Why:** Don't know.
- **Picture:** folder_way
- **Code:** FolderScreen.Way
- **Suggestion:** Change it: a touch area of 40, with the same look.

### B57. Two names for one thing

- **Screen:** Results of “Free up space”; wide; touch and controller
- **Guide:** Further decisions, Same setting, same name (in spirit).
- **Now:** The hint says “To the trash”, the button “Move to trash”.
- **Why:** Don't know.
- **Picture:** results
- **Code:** ResultScreen.hints, ResultScreen.Draw
- **Suggestion:** Change it: “Move to trash” in both.

### B58. The tabs have no widest size

- **Screen:** A folder; wide
- **Guide:** From the canvas to the code, More tabs than fit: a widest size held sideways, and the others are never pushed away.
- **Now:** The tabs take all the room up to the search button. They don't push anything away.
- **Why:** Don't know for certain, no reason is written down. Probably: Woodpile's header has nothing else in the middle.
- **Picture:** folder, folder_song
- **Code:** FolderScreen.Draw (`maxWidth = null`)
- **Suggestion:** Keep, and say in the guide that 384 is Hearth's and Cauldron's.

### B59. The rows of the setup and the themes are drawn by hand

- **Screen:** Setup, steps 1 and 4; every shape
- **Guide:** The Firelight kit: use its parts. Focus: Dense for buttons in a row.
- **Now:** The rows “Match Hearth” and “Use Hearth's button layout” and the pill with the four themes are my own. The themes stand side by side with the `Grow` focus.
- **Why:** Don't know. The theme pill was copied from the other apps' setups.
- **Picture:** setup_1_hearth, setup_4, setup_4_phone
- **Code:** SetupScreen.Row, Themes in SetupScreen.kt
- **Suggestion:** Change the themes to Dense. Ask for both parts in the kit.

### B60. The names of pinned folders don't scroll by

- **Screen:** First screen, and the names under pictures in a grid; every shape
- **Guide:** Further decisions, Long names: the item with the focus shows its full name by scrolling it.
- **Now:** A long name of a pinned folder is cut with “…”, also with the focus. The same goes for the name on a file's tile in the grid; there the heading above shows it, cut in the middle.
- **Why:** Don't know.
- **Picture:** home (short names only)
- **Code:** HomeScreen.Pinned, Thumb in FolderScreen.kt
- **Suggestion:** Change it.

### B61. A file's name in some titles is cut at its end

- **Screen:** Copy or move one file, “Add to …”, Details, and questions about one file; every shape
- **Guide:** Further decisions, Long names: a file's name as a screen's title is cut in the middle.
- **Now:** Pages for pictures, videos and archives do it. The page “Copy <name>” and all windows cut the end, so the kind of file can be lost.
- **Why:** Don't know.
- **Picture:** copy_places (short name), details
- **Code:** TwoSides.Draw, PickFiles.Draw, Details.Draw, Question
- **Suggestion:** Change it.

### B62. A message that only says something stays 5 seconds

- **Screen:** Messages after an interrupted job; every shape
- **Guide:** Shared parts, Messages: 3 seconds. Only one that says what to do may stay for 5.
- **Now:** “The last copy was not finished. Nothing was lost” stays 5 seconds.
- **Why:** Don't know for certain, no reason is written down. Probably: it is long, and about data.
- **Picture:** no picture
- **Code:** App.start (`long = true`)
- **Suggestion:** Keep, and allow it in the guide.

### B63. “Continue” for “Install apps” leads to the start of the update again

- **Screen:** The question “Let Woodpile install apps?” before an update; every shape
- **Guide:** Shared parts, Permissions: Not now, Continue, then Android asks.
- **Now:** After allowing it one has to press “Update” once more. Read in the code, not tried.
- **Why:** Don't know.
- **Picture:** no picture
- **Code:** Updates.download
- **Suggestion:** Change it: go on with the download on coming back.

## C. Unclear in the guide

The guide says nothing, can be read in two ways, or says two different things.

### C1. Where the focus starts in the update window

- **Screen:** Update window; every shape
- **Guide:** Shared parts, Dialogs: the focus starts on Cancel when a text from the internet has to be read first. The kit's own text in FireUpdateDialog says it starts on Update.
- **Now:** It starts on “Update”.
- **Why:** Don't know for certain, no reason is written down. Probably: I followed the kit.
- **Picture:** update
- **Code:** UpdateQuestion
- **Suggestion:** Change the guide: name the update window.

### C2. The tour shows a hint that does nothing

- **Screen:** Tour, card 4; every shape with hints
- **Guide:** Screen layout, 3: a hint is only there while its button does something. Screens, Tours: the matching button in the bar glows.
- **Now:** “X Options” glows there, but X does nothing while the tour is open.
- **Why:** Don't know for certain, no reason is written down. Probably: I took the tour's sentence as the stronger one.
- **Picture:** tour_4
- **Code:** Tour.hints
- **Suggestion:** Keep, and say in the guide that a glowing hint in a tour is only shown.

### C3. The word beside Start

- **Screen:** Every page with a Start menu; every shape with hints
- **Guide:** Screen layout, 3: “Start Menu” is written as one name, and “Menu” is the word in the touch row of the three game apps.
- **Now:** The key “Start” and the word “Menu”; the panel's title is “Menu”.
- **Why:** Don't know who decided it. It has been so since 29 Dec 2026.
- **Picture:** home, menu_home
- **Code:** FolderScreen.hints, HomeScreen.hints, StartMenu.Draw
- **Suggestion:** Keep, and write in the guide that the key is “Start” and the word “Menu”.

### C4. How high a row with a file is

- **Screen:** Every list of files; every shape
- **Guide:** Screens, Settings gives 52 and 54 for settings. Nothing for files.
- **Now:** 44 with one line, 60 with two.
- **Why:** Don't know for certain, no reason is written down. Probably: dates and sizes stand beside the name on wide screens, so one line is enough.
- **Picture:** folder, folder_phone
- **Code:** FileRow in Common.kt
- **Suggestion:** Keep, and add the two numbers to the guide.

### C5. Long file names in lists

- **Screen:** Every list of files; every shape
- **Guide:** Further decisions, Long names: cut with “…”; only a title is cut in the middle.
- **Now:** Names in lists are cut in the middle too. With the focus the whole name scrolls by.
- **Why:** My own decision, as a comment in the code says: the end says what kind of file it is.
- **Picture:** copy_some
- **Code:** FileName and FileRow in Common.kt
- **Suggestion:** Keep, and say in the guide: file names always in the middle.

### C6. Neutral messages

- **Screen:** Messages at the bottom; every shape
- **Guide:** Shared parts, Messages: a lit ember for done, a coal for failed. Nothing for “neither”.
- **Now:** “Still looking” or “Nothing changed” have neither an ember nor a coal.
- **Why:** Don't know for certain, no reason is written down. Probably: nothing was done and nothing failed.
- **Picture:** home_message (with an ember)
- **Code:** App.say, Note
- **Suggestion:** Keep, and add it to the guide.

### C7. What a message covers on narrow screens

- **Screen:** Pages with a row of buttons above the hints; phone with a controller, 4:3 and square
- **Guide:** Shared parts, Messages: 12 above the hint bar. Lessons from Hearth: nothing covers the content.
- **Now:** The pill stands 12 above the hints, so it lies over the row of page buttons for 3 seconds.
- **Why:** Don't know for certain, no reason is written down. Probably: I followed the first sentence.
- **Picture:** no picture (home_message is wide)
- **Code:** under() in Root.kt
- **Suggestion:** Change the guide: 12 above the highest row of buttons.

### C8. L2 and R2 in a text of one line

- **Screen:** Page for a name with Woodpile's keys; every shape with a controller
- **Guide:** Shared parts, Text: L2 and R2 move the caret, written only for texts of several lines.
- **Now:** L2 and R2 do nothing. The caret always stands at the end.
- **Why:** Don't know for certain, no reason is written down. Probably: the guide doesn't ask for it.
- **Picture:** rename_keys
- **Code:** NameQuestion.button
- **Suggestion:** Decide it for all apps. It would help when renaming.

### C9. Glass or solid over a picture and a video

- **Screen:** Picture and video; every shape
- **Guide:** Surfaces: glass over content the app draws itself, solid over a game or a web page. A video is named nowhere.
- **Now:** The buttons over a video are glass, over a dark shade.
- **Why:** Don't know for certain, no reason is written down. Probably: Woodpile draws the video itself.
- **Picture:** video, video_phone, viewer_phone
- **Code:** VideoScreen.Draw, ViewerScreen.Draw
- **Suggestion:** Name pictures and videos in the guide. I would keep glass on the shade.

### C10. The last step of the setup without file access

- **Screen:** Setup, step 5; every shape
- **Guide:** Screens, What a setup asks, 6: it says what is missing. The last button has its own words.
- **Now:** The title is “Almost ready”, but the button still says “Open my files” and leads to a page that can't show them.
- **Why:** Don't know for certain, no reason is written down. Probably: every setup ends with one button, and that page helps on.
- **Picture:** setup_5_no_access
- **Code:** SetupScreen.Draw (Step.DONE)
- **Suggestion:** Decide one word for this case for all apps, such as “Open Woodpile”.

### C11. Names of the setup's steps

- **Screen:** Setup; wide
- **Guide:** Screens, Setup: a step's name in the panel fits its title.
- **Now:** Files: “Access to your files”. Extras: “A few extras”. Look: “Make it yours”.
- **Why:** The words of the setup are decided: Paul decided it (in docs/STATUS.md since 30 Dec 2026). Whether they “fit” the title is open.
- **Picture:** setup_2, setup_3, setup_4
- **Code:** SetupScreen.Step, SetupScreen.title
- **Suggestion:** Keep. Say in the guide how close they must be.

### C12. Our own window before Android asks, in the setup

- **Screen:** Setup, steps 2 and 3; every shape
- **Guide:** Shared parts, Permissions: first our own dialog. Screens, Setup: tasks are cards.
- **Now:** The card goes straight to Android's page. The step's sentence and the card say why.
- **Why:** Don't know for certain, no reason is written down. Probably: the step itself is the explanation.
- **Picture:** setup_2, setup_3
- **Code:** SetupScreen.press
- **Suggestion:** Keep, and say in the guide that the setup needs no window.

### C13. Page buttons that show only after a touch

- **Screen:** Trash, results, copy and move; wide
- **Guide:** Screen layout, 3: hints are touch buttons on a wide screen. The left has one button of the app's own.
- **Now:** With a controller there are no page buttons. After the first touch they appear at the left of the bar.
- **Why:** Don't know for certain, no reason is written down. Probably: a finger looks for a button, and a controller has its hint.
- **Picture:** copy_places, trash, results (all without them)
- **Code:** TrashScreen.Draw, ResultScreen.Draw, TwoSides.buttons (`app.touched`)
- **Suggestion:** The hints can be tapped anyway, so I would leave the buttons out on wide screens. The guide should say it.

### C14. Copying shows two lists beside each other

- **Screen:** Copy and move; wide
- **Guide:** Nothing about two lists. Focus: an accent ring means the focus.
- **Now:** The side in use has an accent edge (1.5) round its whole box and its heading in the accent; an arrow in the accent stands between them.
- **Why:** Don't know for certain, no reason is written down. Probably: one has to see which side the buttons work on.
- **Picture:** copy_some, copy_places
- **Code:** TwoSides.Side
- **Suggestion:** Keep, and add it to the guide as Woodpile's own part.

### C15. A list of choices without a current one

- **Screen:** Restore, and the X window of the first screen and an archive; every shape
- **Guide:** Shared parts, Pickers: a lit ember on the current choice, coals on the others.
- **Now:** These lists have no embers, because nothing in them is “current”.
- **Why:** Don't know for certain, no reason is written down. Probably: a coal would say “off”.
- **Picture:** no picture
- **Code:** Choose (`now = -1`)
- **Suggestion:** Keep, and say it in the guide.

### C16. “STEP 5 OF 5” is very pale on Light

- **Screen:** Setup; Light
- **Guide:** Colours, type and logos: colours come from FirePal.
- **Now:** The accent on the light background is hard to read in small capitals.
- **Why:** The kit draws it. I changed nothing.
- **Picture:** setup_5_light
- **Code:** FireSetupFrame (kit)
- **Suggestion:** The kit could take a darker accent for small capitals on Light.

### C17. Where a running job stands

- **Screen:** Header and Start menu; every shape
- **Guide:** Screen layout: Skewer and Wildfire show their work in the app's own button at the left. Woodpile isn't named.
- **Now:** “Copying 45%” stands beside the clock on every page that has one, and as the second row of the Start menu.
- **Why:** Don't know for certain, no reason is written down. Probably: a copy goes on behind every page, not only behind the first.
- **Picture:** job_behind
- **Code:** JobSign in Common.kt, StartMenu.opts
- **Suggestion:** Keep, and add it to the guide.

### C18. The Trash button while something is being deleted

- **Screen:** First screen; wide
- **Guide:** Shared parts: the app's own button shows an ember and the percentage while something runs.
- **Now:** “Trash” never changes. The sign beside the clock does it.
- **Why:** Don't know for certain, no reason is written down. Probably: see the point above.
- **Picture:** job_behind
- **Code:** HomeScreen.Draw (FireBarButton)
- **Suggestion:** Keep, and name Woodpile in that sentence.

### C19. The dates of files, and how folders are counted

- **Screen:** Every list; every shape
- **Guide:** Nothing about it.
- **Now:** “Today, 14:09”, “Yesterday”, “25 Dec”; “12 files”; “41 GB free of 128”.
- **Why:** Don't know for certain, no reason is written down. Probably: short words that fit a narrow column.
- **Picture:** folder, home
- **Code:** Words in the core and app code; HomeScreen.free
- **Suggestion:** Keep.

### C20. A button to get a video's bars back

- **Screen:** Video and picture with “Hide all”; every shape
- **Guide:** Screen layout: every screen has a header and a bar. Nothing about full-screen content.
- **Now:** The bars go after 4 seconds in a video, and with Y or a tap. Any button or a tap brings them back.
- **Why:** Don't know for certain, no reason is written down. Probably: as video players do.
- **Picture:** viewer_plain, video_subtitles
- **Code:** VideoScreen.Draw, ViewerScreen.press
- **Suggestion:** Keep, and add one sentence to the guide.

### C21. Red or not in the questions of a file app

- **Screen:** Trash
- **Guide:** Colours, type and logos, Red: deleting keeps normal colours. Shared parts, Dialogs: a button that deletes on the side is quiet; the main action has the accent. Screen layout: what can't be undone never has the accent.
- **Now:** See B4: today it is red. If red goes, two sentences of the guide disagree about accent or quiet.
- **Why:** Open.
- **Picture:** no picture
- **Code:** Question.Draw
- **Suggestion:** Say in the guide: “Delete for good” is quiet, never the accent.

## D. Not checked

Screens or shapes without a picture, and what only a real device can show.

### D1. The questions in the trash

- **Screen:** “Delete for good?”, “Empty the trash?”, “Put back?”; every shape
- **Guide:** Shared parts, Dialogs
- **Now:** Only read in the code (B4).
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** TrashScreen.emptyAsk, TrashScreen.ask
- **Suggestion:** Add a picture of each.

### D2. Restoring in the settings

- **Screen:** The list of backups and what follows; every shape
- **Guide:** Shared parts, Pickers; Screens (asks first)
- **Now:** Only read in the code (B7). The setup's card has a picture (setup_2_backup).
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** Backups.restore, Choose
- **Suggestion:** Add a picture.

### D3. Access that was refused

- **Screen:** Settings, System, Access; every shape
- **Guide:** Shared parts, Permissions
- **Now:** Only read in the code (B8).
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** App.settingsPages
- **Suggestion:** Add a picture with “Not allowed”.

### D4. An update that is loading

- **Screen:** The update row with a percentage, and one that failed; every shape
- **Guide:** Shared parts, Update and A download looks the same
- **Now:** Only read in the code (B10). update_row shows a new version, not the download.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** FireUpdateRow, Updates.download
- **Suggestion:** Add a picture.

### D5. Windows of the other jobs

- **Screen:** Unpacking, packing, adding, deleting, putting back, opening; every shape
- **Guide:** Shared parts, Not downloads
- **Now:** Only copying has a picture.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** App.run, JobWindow
- **Suggestion:** Add pictures of unpacking and deleting.

### D6. Password of an archive by touch

- **Screen:** Archive with a password; phone
- **Guide:** Shared parts, Text
- **Now:** Only the page with keys has a picture (password_keys).
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** NameQuestion.Draw, ArchiveScreen.ask
- **Suggestion:** Add a picture.

### D7. Choosing files to add to an archive

- **Screen:** The page “Add to …”; every shape; touch and controller
- **Guide:** Screen layout; Shared parts, Marking several
- **Now:** Only read in the code.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** PickFiles
- **Suggestion:** Add pictures, wide and phone.

### D8. Pages that are loading

- **Screen:** Folder, archive, space, search; every shape
- **Guide:** Shared parts, Loading
- **Now:** Only read in the code (B31 and B32).
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** as in B31 and B32
- **Suggestion:** Add one picture once it is changed.

### D9. Archive, trash, results, space, copy and move on 4:3 and square

- **Screen:** These pages; 4:3 and square; touch and controller
- **Guide:** Screen layout; Further decisions, Screen shapes
- **Now:** They use the narrow layout. The tests measure windows and buttons there, but nobody looked at the pages.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** Frame in Common.kt and the pages
- **Suggestion:** Add a picture of each on 4:3, and of the trash on square.

### D10. Picture and video on 4:3 and square

- **Screen:** Picture and video; 4:3 and square
- **Guide:** Screen layout; Further decisions, Phones keep clear of the camera
- **Now:** Only read in the code.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** ViewerScreen.Draw, VideoScreen.Draw
- **Suggestion:** Add a picture of each.

### D11. First screen, folder and tour without a controller on 4:3 and square

- **Screen:** These pages; 4:3 and square; by touch
- **Guide:** Screen layout, action buttons
- **Now:** I looked at them once in temporary pictures for rc10, and they were clean. Nothing in the repo keeps them.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** HomeScreen.Draw, FolderScreen.Phone, Tour
- **Suggestion:** Add them.

### D12. First screen on a square screen

- **Screen:** First screen; square; with a controller
- **Guide:** Screen layout
- **Now:** Seen only behind the tour's cards.
- **Why:** Not checked. There is no other reason.
- **Picture:** tour_2_11, tour_5_11 (dimmed)
- **Code:** HomeScreen.Draw
- **Suggestion:** Add a picture.

### D13. The settings in more shapes

- **Screen:** Settings: square, phone held sideways, and most pages on 4:3 and phones
- **Guide:** Screens, Settings
- **Now:** Only the cards, Look and sound (phone) and System (4:3) have one.
- **Why:** Not checked. There is no other reason.
- **Picture:** settings_phone, settings_look_phone, settings_system_43
- **Code:** SettingsHome, SettingsPage
- **Suggestion:** Add the square ones.

### D14. Windows on phones

- **Screen:** Details, pack, unpack, order, update, What changed, trouble, slider, learning, crash; phone
- **Guide:** Shared parts, Dialogs
- **Now:** FitTest opens each on a small phone and measures its buttons. Nobody looked at them.
- **Why:** Not checked. There is no other reason.
- **Picture:** taken_name_phone, about_phone, rename_phone, camera_window_phone
- **Code:** Windows.kt, SettingsScreens.kt, CrashScreen
- **Suggestion:** Add three of them.

### D15. The X window of the first screen and of an archive

- **Screen:** First screen and archive; every shape
- **Guide:** Shared parts, Long-press
- **Now:** Only read in the code (B36).
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** HomeScreen.options, ArchiveScreen.options
- **Suggestion:** Add a picture once it is changed.

### D16. Cards of the tour without a picture

- **Screen:** Cards 1, 3 and 4 on phones; 3 to 5 on 4:3; 1 and 3 on square
- **Guide:** Screens, Tours
- **Now:** TourTest measures every card on every shape. Not each was looked at in the repo.
- **Why:** Not checked. There is no other reason.
- **Picture:** tour_2_phone, tour_5_phone, tour_1_43, tour_2_43, tour_2_11, tour_4_11, tour_5_11
- **Code:** Tour
- **Suggestion:** Add card 1 on a phone and card 4 on 4:3.

### D17. Phones held sideways

- **Screen:** Everything but a folder, a video and one step of the setup
- **Guide:** Further decisions, Phones keep clear of the camera
- **Now:** They use the wide layout, but are lower than a handheld.
- **Why:** Not checked. There is no other reason.
- **Picture:** folder_side, video_side, setup_3_side
- **Code:** Root.kt
- **Suggestion:** Add the first screen, the settings and the search.

### D18. Light, AMOLED and the accents on most pages

- **Screen:** Every page
- **Guide:** Colours, type and logos
- **Now:** Light: first screen, folder, Start menu, search, settings, video, setup, splash. AMOLED: first screen, Start menu, search. Flare: first screen. Of the other accents only few are seen anywhere.
- **Why:** Not checked. There is no other reason.
- **Picture:** home_light, folder_light, home_amoled, home_flare and others
- **Code:** App.pal
- **Suggestion:** Add the trash and an archive on Light, and a picture with a cool accent.

### D19. Marked files with a controller on narrow screens

- **Screen:** A folder with marked files; phone, 4:3 and square; with a controller
- **Guide:** Screen layout, 3
- **Now:** Only read in the code.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** FolderScreen.Phone, BigKey
- **Suggestion:** Add a picture.

### D20. Messages above the page buttons

- **Screen:** A message on a phone or 4:3 with a row of buttons
- **Guide:** Shared parts, Messages
- **Now:** Reckoned from the code. Only the message for closing has a phone picture.
- **Why:** Not checked. There is no other reason.
- **Picture:** home_closing_phone
- **Code:** under() in Root.kt
- **Suggestion:** Add a picture.

### D21. A file from another app

- **Screen:** Picture, video, archive and song opened by another app; real device
- **Guide:** Shared parts, Closing an app
- **Now:** Tests cover the steps. The other app itself was never there.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** App.openFor, App.goBack
- **Suggestion:** Only Paul can try it.

### D22. Clock and battery over a picture and a video

- **Screen:** Picture and video; Paul's handheld
- **Guide:** Screen layout, 1
- **Now:** I expect none (B3).
- **Why:** Not checked. There is no other reason.
- **Picture:** viewer, video (misleading)
- **Code:** MediaScreens.kt
- **Suggestion:** Only Paul can confirm it now, or I with a test without a fixed time.

### D23. A real update with its backup

- **Screen:** Settings, System; from rc10 to rc11
- **Guide:** Shared parts, A backup before every update
- **Now:** The tests use GitHub's answer from a file. The real way was never seen by me.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** Updates.ready, Backups.beforeUpdate
- **Suggestion:** Only Paul can try it.

### D24. A real SD card

- **Screen:** Copying, moving, searching, and pulling the card out
- **Guide:** The Hearth folder, Copying and moving; The SD card is out
- **Now:** The tests use folders that act as a card.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** the files in core/
- **Suggestion:** Only Paul can try it.

### D25. Fingers on a real phone

- **Screen:** Large buttons, dots, holding, the back gesture, the keyboard over a window
- **Guide:** Screen layout; Shared parts, Closing an app
- **Now:** The tests tap by position. How it feels is open.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** Common.kt, MainActivity.kt
- **Suggestion:** Only Paul can try it.

### D26. Real controllers

- **Screen:** Letters of a Nintendo and an Xbox layout, moving sticks, unplugging
- **Guide:** Screens, The confirm button; Screen layout, When hints show
- **Now:** The tests send Android's button codes.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** MainActivity.kt, SettingsScreens.kt
- **Suggestion:** Only Paul can try it.

### D27. Real cameras in the display

- **Screen:** Phones with a hole in the middle, at the side and in a corner; upright and sideways
- **Guide:** Further decisions, Phones keep clear of the camera
- **Now:** The tests use a cutout as Android reports it, held upright.
- **Why:** Not checked. There is no other reason.
- **Picture:** camera_folder_phone, camera_window_phone
- **Code:** Strip and stripHeight in Common.kt
- **Suggestion:** Only Paul can try it.

### D28. Sounds, vibration and movement

- **Screen:** The whole app
- **Guide:** Sounds; The idea; Screens (animations off)
- **Now:** The tests note which sound would play and stand still for pictures. I heard and saw none of it.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** Sounds in App.kt, Root.kt
- **Suggestion:** Only Paul can try it.

### D29. Music and videos as they play

- **Screen:** Several kinds of files, subtitles, the screen off, buttons in the notification
- **Guide:** Nothing about it
- **Now:** The pictures of videos use a drawn picture, not a real player.
- **Why:** Not checked. There is no other reason.
- **Picture:** video, video_subtitles
- **Code:** player/, VideoEngine
- **Suggestion:** Only Paul can try it.

### D30. Match Hearth with the real Hearth

- **Screen:** Look, buttons, volume, folder
- **Guide:** Further decisions, Match Hearth; Sounds, Handed over
- **Now:** The tests answer in Hearth's place.
- **Why:** Not checked. There is no other reason.
- **Picture:** settings_hearth, settings_look_hearth, settings_controls_hearth
- **Code:** HearthLink.kt
- **Suggestion:** Only Paul can try it.

### D31. TalkBack

- **Screen:** The whole app
- **Guide:** Further decisions, TalkBack
- **Now:** Labels are in the code, but I never went through the pages for it and nobody listened to it.
- **Why:** Not checked. There is no other reason.
- **Picture:** no picture
- **Code:** Modifier.item in Focus.kt
- **Suggestion:** A test for icon-only buttons without a label; the rest only on a device.

### D32. The small scroll of the first screen

- **Screen:** First screen; Paul's handheld
- **Guide:** The same everywhere, 5
- **Now:** The test uses 1920 × 1080 and a phone held sideways. Whether it stands still on Paul's device is his to see.
- **Why:** Not checked. There is no other reason.
- **Picture:** home_pin_1080
- **Code:** HomeScreen.tiles
- **Suggestion:** Only Paul can try it.
