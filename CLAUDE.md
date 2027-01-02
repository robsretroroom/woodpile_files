# Woodpile

**To take over: read this file, then `docs/STATUS.md`, then wait for Paul.**

Woodpile (package `app.hearth.woodpile`) is the file app of Paul's Firelight family: files, archives, pictures, music and videos in one app, for gaming handhelds and phones with Android 12 or newer. Paul (GitHub: robsretroroom) writes from Vienna; answer in short, plain English. A "guide chat" owns the shared kit and guide; Paul carries messages between it and this chat.

Before you change anything on screen, read `firelight_kit/FIRELIGHT.md`. Use the kit's parts and values. Never change the kit or the guide here. If a rule is missing or unclear, stop and tell Paul, so he can ask the guide chat.

`firelight_kit` is a submodule: `git submodule update --init firelight_kit` fetches it.

## Where what is

- `core/` holds everything that touches files (copying, moving, the trash, archives). It has no Android in it, and its tests work on real files. No file may ever get lost: a change there needs a test.
- `app/` holds the screens (`ui/`), the player (`player/`) and the settings. `ui/Focus.kt` has the focus: every page is a `Layer` whose items have names. `ui/Root.kt` has the scale: one unit is a share of the short side, so a 412 wide phone has about 458.
- `docs/checklist.md` answers the guide's questions with file and test. `docs/firelight-pictures/` holds the picture of every screen.
- Work happens on the branch `firelight-kit`. A push there never releases anything. `main` holds only the readme and the licence until the full 0.3.0.

## Building and testing

- **How tests are run** stands in the guide, "Testing without waiting": after a failed run find everything, put it right in one go, run only the class that failed, and the full run once at the end.
- **On GitHub, about 6 minutes** (`.github/workflows/build.yml`): the app, the screens with their pictures, files and archives, and a real Android 12 and the newest one. `tools/check.sh` waits for the newest run, says what passed, and puts the new and changed pictures into `build/pics`; all of them are in the run's artifact "pictures". `[only WalkTest]` or `[only WalkTest CutTest]` in a commit message runs just these classes. Look at all changed pictures together, on one sheet.
- **In the chat:** JDK 17, Gradle 8.11 and Android's SDK (platform 36). Paul accepts Google's licence for it: this chat and every later one for Woodpile may download it into its own workspace, outside the repo, without asking again. If Google's servers can't be reached, don't look for a way around it: GitHub builds. `gradle :app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin` before each push. The library server often says "429": `--max-workers=1`, wait, and after 15 minutes leave it to GitHub. The screens' tests run here too, in about 3 minutes: `gradle :app:testDebugUnitTest --max-workers=1`; their pictures land in `app/build/screens`.
- **Files and archives in the chat:** `tools/host-libarchive.sh build/host` builds the app's libarchive for the computer the archive tests run on. Then `WOODPILE_SMALL_STORAGE=/mnt/small gradle :core:test`, with a tmpfs of 24 MB there.
- `gh api` works, `gh` commands that need GraphQL don't. Commits: `Claude <noreply@anthropic.com>`.

## A test version ("rc"), when Paul says "start"

1. With a new kit: check out its commit in the submodule, and read its part of the kit's `CHANGES.md` and only what is new in the guide.
2. Raise `versionName` and, by one, `versionCode` in `app/build.gradle.kts`. Write its part of `CHANGELOG.md`, with the kit's commit. Push to `firelight-kit`.
3. A changed picture that nobody asked for is a fault: stop and tell Paul. Else `python3 tools/firelight-pictures.py update build/pics docs/firelight-pictures`, and commit.
4. When every test ran and passed and only the expected pictures changed, push the same commit (its tests aren't run a second time: `tools/already-tested.sh`, when nothing but `docs/` changed since) to `release-<version>` (such as `release-0.3.0`): the workflow publishes it as a pre-release. Look that it is there, with the APK and its checksum.
5. Bring `docs/STATUS.md` up to date and report.

## Paul's rules

- **Build only on "start".** What he reports or wishes goes on the list in `docs/STATUS.md` until then; new ideas too, never built unasked.
- **Stop before the release and report first** when a version changes copying, moving, deleting, restoring, the trash, archives, saves or backups, brings root, or could lose data. The guide chat reads that report.
- A full release and any push to `main` need his word.
- Ask only when data could get lost or something goes against one of his decisions. When it does, stop there and ask before changing it.
- **The report has ten lines at most:** version, tests, changed pictures and why, what only he can try.
- **Going back by going forward:** never offer or build an older version, because Android refuses it without root and older versions may not read the newer data. When a version is bad, the last good one is released again under a higher number, after checking that it reads what the bad one wrote. Everyone then gets it through "Update".
- Never ask for a key or password. The signing key is his; its four secrets are in GitHub, and the workflow releases nothing signed with another key.
- The repo is public: nothing private in it.
- Change `docs/STATUS.md` with every version and every decision of his. What is done goes out, git keeps it. It stays one page and copies nothing from the guide.
