# The guide's 17 questions, answered for Woodpile 0.3.0-rc33

Kit gamma (`3246816`), and the newest guide. What is still open stands in `STATUS.md`. Paths are under `app/src/main/kotlin/app/hearth/woodpile/`.

1. **Updates.** One row under System, Updates (`FireUpdateRow`, `ui/SettingsScreens.kt`, `SettingsPage.Draw`; `ui/Updates.kt`). It checks and says that there is a new version; a press opens the dialog with Later and Update, never by itself. While it loads a press only says how far it is. Nothing new: "Up to date" at the right. No internet: the kit's words for "GitHub can't be reached".
2. **Shared settings.** "Match Hearth", "Use Hearth's button layout", "Confirm button" (setup), "Button layout", "Learn the confirm button", "Letter on the button", "Theme", "Accent colour", "Interface sounds", "Sound volume", "Vibration", "Animations", "Controller". There is no quick menu.
3. **Pages.** Files, Player, Hearth | Look and sound, Controls, System (`settingsPages`, `ui/SettingsScreens.kt`). Paul said yes to the first three.
4. **Hints** show from 640 wide on, or with a controller (`showsHints`, `ui/App.kt`).
5. **Controller.** The kit's `FireController`; also a moved stick counts (`MainActivity.kt`). It is gone when Android says so.
6. **Touch.** Every hint and L1/R1 can be tapped (`hintsOf`, `ui/Common.kt`). On a phone: three dots on each row, buttons in the lower bar, a long tap marks.
7. **L1 and R1 in Settings:** `Tab`, the next page round and round, focus on its first row; the kit's highlight slides (`SettingsPage.turn`).
8. **Sounds.** A `Select`, B `Back`, moving `Move`, the end `Edge` (once while held), a message `Notify` (when, and when not: see "Kit alpha"), pages `Tab`, keys the key sounds (`Sounds`, `ui/App.kt`).
9. **One sound for one press:** yes, the one that says most (`Sounds.once`); test `oneSoundForOnePress`.
10. **With animations off** only what follows a finger moves. Videos, songs and moving pictures (GIF) play on: they are content.
11. **Focus.** After a dialog: where it was. After a page change: the first row. Back from a folder: on that folder; from a picture: on the picture shown last; after deleting: on the next file (`Layer.settle`, `Layer.rescue`, `ui/Focus.kt`; `WalkTest`).
12. **Locked rows** say "Set in Hearth", with the kit's lock. The focus stops on each, also on the colours; A does nothing there and "A Select" leaves the bar, and "About this setting" says why and where to change it. Only a tap says "Hearth sets this. See Settings, Hearth" (`WalkTest.rowsThatHearthSets`): Theme, Accent colour, Sound volume with Match Hearth; Button layout, Learn the confirm button and (only when Hearth sends a letter) Letter on the button with Hearth's layout.
13. **Match Hearth** takes over theme, accent and sound volume. The buttons are a switch of their own.
14. **Themes.** Dark, Light, AMOLED and Flare from the kit's palette, no colour of Woodpile's own. Over pictures and videos the look is always Dark.
15. **Empty, error, download.** An icon that fits the page (`FireDimIcon`), else the logo (`FireDimMark`), a title, a sentence and a button that helps (`State`, `ui/Common.kt`); `FireStateScreen` for a video that can't be played and for missing file access; never a coal; `FireDownloading` for copies and the update.
16. **Setup.** Welcome (Hearth's two switches when Hearth is there, then the confirm button), Files, Extras, Look (not with Match Hearth), Done. Without file access the last step says "Almost ready" and where to allow it (`ui/SetupScreen.kt`).
17. **Artwork words:** not in Woodpile.

## The three passages of 29 December

- **"About this setting" always fits:** `AboutTest` opens every text the panel can show, with and without Hearth, set in Hearth and with the longest update title, at 640 x 360 and 760 x 400, with normal and the largest letters; the kit's `FireAboutFit.cut` is never called. No text is longer than 140.
- **After a restored backup in the setup** the next step opens and the focus stands on what comes next: `WalkTest.afterARestoredBackupTheSetupGoesOn`.
- **What was set by hand stays,** and learning the button keeps "Use Hearth's button layout" off: `SetupScreen.keep`, `LogicTest.whatWasSetByHandInTheSetupStays`.

## Kit 36

- **Every window on the smallest screen, every button with its full height:** `FitTest.everyWindowFitsOnTheSmallestScreen` and `everyWindowFitsOnASmallPhone`. They also walk through each window: what has the focus is in view, and what is too long can be read to its end. A window that isn't in the test's list makes it fail.
- **Every list has its fade:** `FitTest.everyListHasItsFade`. There are no exceptions at the moment.
- **The setup's ways:** down leads to the buttons and up back to the step, on every step (`FitTest.theWaysThroughTheSetup…`); all three cards of the first step are in view (`allThreeCardsAreInView`).
- **Lists scroll only when they have to**, and the row with the focus stands clear of the fade (`Air`, `Modifier.follow`, `LookTest`).

## Kit 37

- **The bar:** "Trash" is a `FireBarButton`, on 4:3 with a controller too; every bar goes through `fireInOrder` in `hintsOf`, by the role of the button (`LookTest.theHintsStandInOneOrder…`, also with swapped letters).
- **The search** is `FireSearchScreen` with `fireSearchHints` and `fireSearchOrder` (`LookTest.theSearchIsTheSameAsInTheOtherApps`). Woodpile keeps its button for the place and its own words.
- **Shift is L1** on every page for typing.
- **Sizes of text** come from `FireType` (`FitTest.textSizesComeFromTheKit`).
- **The picture check** names every changed picture with its number of changed pixels; only a colour that moves by 2 of 255 or less counts as noise.

## Kit 38

- **Settings is the first row** of the Start menu, a running copy the second (`WalkTest.settingsIsTheFirstRowOfTheMenu`).
- **The round arrow** stands on every page behind another one (`WalkTest.theArrowStandsOnEveryPageBehindAnother`). The logo stands on the start page and in a folder with its tabs.
- **The splash** plays after every finished setup, not when it is left early (`WalkTest.theSplashAfterEveryFinishedSetup`).
- **Updates** take the highest version with an APK, whatever GitHub's order (`LogicTest.updatesTakeTheHighestVersion`). "Include pre-releases" is on in a test version until someone chooses (`testVersionsAreIncluded…`).
- **The tour** outlines no row of a list, so its holes stay 12.
- **The icon** is `#2C8025`. Woodpile has no ready-made pictures of it: Android 12 and later draw it from its parts.

## Kit 39

- **The setup on a phone held upright, 360, 411 and 412 wide:** Back, Skip and Next stand 16 above the edge, 56 high, at one place in every step, no word is cut, and nothing of the step touches them (`FitTest.theWaysThroughTheSetup…`). A controller's first press moves nothing and takes no focus away (`theFirstPress…`).
- **Android's own bar** is hidden in the whole app; `DeviceAppTest` looks at that on both Androids.
- **An open keyboard:** no step of the setup has a box for text, so none can open there.

## Kit 40

- **The backup before an update** (`Backups.beforeUpdate`, `Updates.ready`): after the download, before Android's window. Only when something changed since the newest, among the ten, silent. When it fails or the Hearth folder is not there, `noBackup` asks, with the focus on "Not now"; without a Hearth folder it asks too (`LogicTest.aBackupBeforeEveryUpdate`, `withoutAHearthFolder…`, `withTheCardOut…`, `whenTheBackupFails…`).
- **The same order everywhere:** `WalkTest.theSettingsStandInTheGuidesOrder`.
- **About and Licences:** `AboutWindow`, `LicencesScreen` and `LicencePage` with the kit's parts (`ui/SettingsScreens.kt`).
- **Icons:** the trash can, the film, the folder, the archive, the lock and the storage; the results of "Free up space" take the icon of their row. The logo stays on "Woodpile can't see your files yet", "Looking inside…" and the search.
- **Long file names as titles** are cut in the middle: pictures, videos and archives (`FireScreenTitle(fileName = true)`).

## Kit 41

- **The setup** uses `FireSetupFrame` with `FireWideButton`s (`Wide`, `ui/Common.kt`) and has no hints, nor have the windows in it (`FitTest.windowsInTheSetupHaveNoHints…`); "Back" shows the printed letter while a controller is in use. Only "Next" and the last step's button have the accent, "Skip" is glass. The buttons stand at one place in every step on 16:9, 4:3, 1:1 and phones both ways, and a controller's first press moves nothing (`FitTest.theWaysThroughTheSetup…`, `theFirstPress…`).
- **The actions of a page** on a narrow screen without a controller are a `FireWideRow` (`wide` of `Frame`): start, folder, marked files, trash, results, copy and move, archives and picking files (`FitTest.theActionsOfAPageAreOneLargeRow…`). "Empty the trash" never has the accent.
- **The camera** held upright: the strip holds its room, the header follows directly, and windows begin below it (`ShotsCameraTest`, with a cutout as Android reports it).
- **Hints:** each has its `onClick` (`hintsOf`), and a tap anywhere in the bar's height counts (`WalkTest.aTapAboveAHintCounts`).
- **The tour:** A is "Next", on the last card "Open my files" (`WalkTest.theToursNext`). On the card that button stands at the right edge, "Back" and "Skip tour" at the left (`FitTest.theToursButtons…`).
- **Licences:** the kit joins the lines, and lines made only of dashes or equals signs are left out, by the kit too; `LicenceTextTest` checks the words of every file and Fontconfig's comments.

## Kit 42

- **Every action can be reached:** `ReachTest` has every action of every menu by name and does each one, sideways, upright and on 4:3, with a controller and with a finger. It passed on the old menus first. There are no exceptions any more.
- **By finger alone,** on a narrow screen without a controller (`App.wideRow`): "View" in a folder's header, the three dots beside "All" while marking (`FolderScreen.Phone`), three dots on every row of an archive (`RowDots`, `ui/Common.kt`) and "Unpack 2 marked" (`ArchiveScreen`). Holding opens the menu of X on the first screen (`HomeScreen.hold`). `StepsTest.byFingerAlone…`, `withAControllerNothingIsNew…`, `holdingOnTheFirstScreen…`, `theNewButtonsHaveAFocus`, `aFullHeader…`.
- **The tour's card never covers what it explains** (`Tour.plan`, `ui/Tour.kt`): the page scrolls first, then the card stands beside, above or below. `TourTest` measures every card, forwards and back, with one and two storages and up to 11 pinned folders, on every shape of screen.
- **Nothing beside the tour's light shines:** on a scrolled page it ends where the page begins (`Plan.top`, `TourTest.theHeaderStaysDark…`). "Trash" is left out only under a card whose hints need its place, never under the last one (`HomeScreen.trashGives`, `TourTest.trashOn…`, `trashIsDrawnOrNot`).
- **The line beside a folder's name,** on a narrow screen without a controller: the longest of "SD card, 23 files", "SD card" and nothing that fits whole (`FolderScreen.longest`, `StepsTest.theLineGetsShorter…`). With a controller, on wide screens and while marking it is as before.
- **The first screen keeps still:** where the page is too long by 12 or less, the row of tiles gives that up (`HomeScreen.tiles`, `StepsTest.theFirstScreenKeepsStill…`, also on 1920 x 1080 and a phone held sideways).
- **The Start menu in a folder:** "View" with List or Pictures, then "Sort by" (`StartMenu`, `ui/Windows.kt`; `StepsTest.theStartMenuInAFolder`).
- **The search:** "Search everywhere" (`wider` in `SearchScreen`, `ui/TextEntry.kt`) and `fireSearchBelow` (`StepsTest.searchEverywhere…`, `onASquareScreenTheResultsStandBelow`).
- **Closing:** `App.askClose` and `App.goBack` (`ui/App.kt`), drawn in `ui/Root.kt` with `FireKeyMessage`. `moveTaskToBack`, never `finish` (`AndroidDevice.leave`). A tap counts when the finger leaves the screen, because Android's gesture begins as a touch and is then cancelled. `StepsTest`, `StartTest` and, during a copy on a real Android, `DeviceAppTest`.
- **A file from another app:** `App.openFor`; a start by itself ends it (`StepsTest.aFileFromAnotherApp…`).
- **The settings** open on the page opened last (`App.settingsPage`), and "About this setting" is 244 wide (`ABOUT_WIDTH`). No text had to be shortened (`AboutTest`).
- **The tour and the windows:** Start ends the tour on every card, and hint and button never show together (`StepsTest.startOnlyEndsTheTour…`); buttons beside the main one and "Close" are `Quiet` (`buttonsBesideTheMainOneAreQuiet`).
- **Two keys in one hint** have an action each: `onFirst` in `hintsOf` (`StepsTest.aTapOnEachOfTwoKeys`).
- **Android's large letters** change nothing: Woodpile sizes its text by the screen (`StepsTest.largeLettersChangeNothing`).

## Kit 43

- **No button of a window or of the tour is glass or red:** `FitTest.noButtonOfAWindowIsGlass` looks at each one as it is drawn, in every window, and at the code.
- **The tour's dark layer takes every finger:** `KitTest.nothingBehindTheTour…` taps and pulls beside every card and on what is lit, on four shapes; the card's buttons and the hints work.
- **The window for a value** is `FireSliderDialog` with `fireSliderHints` (`SliderWindow`, `ui/SettingsScreens.kt`; `KitTest.theSlider…`).
- **The menus** of X and Start are `FireMenuRows` (`ItemMenu`, `StartMenu`, `ui/Windows.kt`; `KitTest.theMenuOfX…`).
- **Nothing gets lost,** with real files: `KitTest.restoringAsksFirst`, `deletingTwoForGood…`, `deletingAllMarked`; `LogicTest` for the backup before an update.
- **An update loads once and goes on after "Install apps":** `KitTest.anUpdateLoadsOnce`, `theUpdateGoesOn…`.
- **The time on every page:** only the kit of the tests sets it, for pages and pictures alike (`noPageTakesTheTestsClockAlone`). The sign of a job: see "Kit gamma".
- **The search on square screens:** `fireSearchLow`, `fireSearchRows`, `fireSearchKeyHeight` (`KitTest.threeResultsOnASquareScreen`).
- **Pictures in every shape** of what kit 43 changed: `ShotsShapesTest`.
- **The open tab stays whole** beside a running job: the kit does it (`KitTest.theOpenTabStaysWhole…`).
- **While the confirm button is learned nothing has the focus** (`Layer.noFocus`, `LearnWindow`; `KitTest.waitingForTheButton…`).
- **The words over a video** are the long ones where they all fit, else the short ones (`KitTest.theVideosWords…`).
- **No word is cut anywhere:** `CutTest` goes through every page, state, menu and window on eight shapes, by finger, with a controller and with large letters. It also looks for what lies over something else or leaves the screen, and walks the page for a name or a password with the D-pad.

## Kit alpha

- **The accent** goes through `fireAccent` once (`App.pal`), also when its name came from Hearth; the twelve on Light are the round's (`ShotsGlassTest.theAccentsOnLight`, `theAccentFromHearthOnLight`). Small text in it takes `accentText`: "New files", "Last opened", the side that is copied to.
- **The picture of a theme** stands beside its row, never while Hearth sets it (`ShotsGlassTest.thePreviewGoesWithTheFocus`).
- **The chime** and what waits while Woodpile isn't on the screen: `App.say`, `ring`, `left`, `arrived`, `tellNews` (`ui/App.kt`); every case has a test in `ChimeTest`.
- **Quicker tests:** the kit's `QuickClock`, and `FreshFrames` of our own.
- **Light and AMOLED** in 4:3, square and on a phone: `ShotsGlassTest.kt` (`Looks…`). Woodpile doesn't follow Android's text size.

## Kit beta

- **"See-through menus"** (`Settings.seeThrough`, off at first, in the backup like the other settings): glass are `StartMenu`, `ItemMenu` and `Choose`, except "Restore", "Kind of archive" and "Which letter is on that button?" (`glass = false`), and nothing over a video (`App.overVideo`). `SeeThroughTest` opens every window of the app with the switch on and off, on Dark, Light and AMOLED, and compares the pixels; `ShotsGlassTest` has the pictures.
- **One still for windows that follow each other:** `FireStillKeep` in `ui/Root.kt` (`SeeThroughTest.oneStillForAll`).
- **The bar behind a window:** the dimmed layer always covered the whole screen here. The app's button at the left of the bar goes while a window or the menu of X is open (`Frame`, `SeeThroughTest.theBarsButtonGoes`).
- **Closing with B** when it is let go, and only when it went down in Woodpile: `App.bDown`, `bUp`, `forgetB` and `MainActivity.dispatchKeyEvent` (`SeeThroughTest.bClosesWhenItIsLetGo`, `aFileFromAnotherAppToo`, `StartTest.bLeavesWhenItIsLetGo`).
- **"B Cancel"** also in the window for a name with Android's keyboard (`SeeThroughTest.bCancelsATypedName`).
- **Large letters** need no test here: Woodpile has sizes of its own.

## Kit gamma

- **The sign for running work** has one place (`ui/Common.kt`): held upright `Strip`, else `HintBar` with room for it on every page, `OverSign` over a picture or a video, and `CornerSign` where a page has neither strip nor bar; there `App.cornerRoom` gives whatever scrolls more room at its end, always. `LocalFireWork` is set in `Working` (`ui/Root.kt`), not in the setup and not in the bar of the tour. The kit's own pages stand in `KitPage`, with our bar below. Nothing of it is left in a header. `SignTest`: once on every page, at its place, and nothing else moves, in ten shapes; the bars that are too full for it stand there by name.
- **Both menus** (`Layer.isMenu`, `menuLow`): the page's bar stays, the hint that opened the menu stays lit with the ring round its key (`litHint`), X and Start close what they opened, and both end on one line. `MenuTest`.
- **On a square screen** "Trash" shows only its icon (`App.square`, `SignTest.theTrashOnASquareScreen`).
- **"Share" and "Open with"** (`ui/ShareWindow.kt`, `AndroidDevice.takers` and `hand`): `ShareTest`, and `DeviceTest.theAppsForAFile` on both Androids. Used last: `Settings.lastShare` and `lastOpen`, never in the backup.
- **"See-through menus" follows Hearth** (`App.seeThrough`, `HearthLink`): `ShotsGlassTest.theSwitchFollowsHearth`. Its text fits at 800 x 400 (`AboutTest`).
