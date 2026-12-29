# Woodpile

Before you change anything on screen, read `firelight_kit/FIRELIGHT.md`. Use the kit's parts and values. Never change the kit or the guide here. If a rule is missing or unclear, stop and tell Paul, so he can ask the guide chat.

`firelight_kit` is a submodule: `git submodule update --init firelight_kit` fetches it.

- `core/` holds everything that touches files (copying, moving, the trash, archives). It has no Android in it, and its tests work on real files. No file may ever get lost: a change there needs a test.
- `app/` holds the screens and the player.
- `tools/host-libarchive.sh build/host` builds the app's libarchive for the computer the archive tests run on.
- Work happens on the branch `firelight-kit`. A push there never releases anything. No push to `main` and no release without Paul's word.
