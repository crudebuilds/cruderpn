# Releasing

1. Raise `versionName` and `versionCode` in `app/build.gradle.kts`, also from one candidate to the next: `0.8-rc1`, `0.8-rc2`, then `0.8`.
2. Give `CHANGELOG.md` a section `## 0.8` with what changed for the people who use the app. It becomes the text of the release and of its candidates.
3. If the app looks different now, make the film in the README anew with `docs/film.sh`. What happens in it is in `FilmTest.kt`.
4. Merge that into `main`. Then, on GitHub: Actions, Release, Run workflow.

The workflow runs every check, builds the signed app and publishes it with its SHA-256 sum, under a new tag such as `v0.8-rc1`. A candidate is marked as a pre-release.
It stops if there is such a tag already, or if the changelog says nothing about the version.

## Once, before the first release

Make a key, and keep a copy in a safe place. **Android only accepts an update signed with the same key. If it is lost, everyone has to remove the app, and loses their stack.**

    keytool -genkeypair -keystore release.jks -alias cruderpn -keyalg RSA -keysize 4096 -validity 20000
    openssl base64 -A -in release.jks

On Windows, `keytool` is in the `jbr\bin` folder of Android Studio, and this does the same as the second command in PowerShell:

    [Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\release.jks"))

In the repository on GitHub, make an environment called `release` (Settings, Environments) and give it four secrets:

| Secret | |
|---|---|
| `CRUDERPN_KEYSTORE_BASE64` | What the second command printed |
| `CRUDERPN_KEYSTORE_PASSWORD` | The password of the file |
| `CRUDERPN_KEY_ALIAS` | `cruderpn` |
| `CRUDERPN_KEY_PASSWORD` | The same password again, because `keytool` gives the key the one of the file |

Never put `release.jks` into the repository. `.gitignore` keeps it out.

To build a signed release on your own computer, set `CRUDERPN_KEYSTORE` to the path of the file and the other three as above, then run `./gradlew :app:assembleRelease`.

## Google Play

Google takes a bundle (`.aab`) instead of an app file. Every run of the Release workflow keeps one, called `google-play`, at the bottom of its page under Actions.

Before the first upload, give Google the key from above under Play App Signing, instead of letting it make one. Then the app from Google Play and the one from GitHub are signed alike,
and each can update the other.

The texts and pictures for the store page are in `fastlane/metadata/android/en-US`. `docs/store.sh` makes the pictures anew from the app itself, after its look has changed.

Settle the price before the app is first published: Google never lets a free app become a paid one, only the other way round.

The privacy policy that Google asks for is `PRIVACY.md`. In the Data safety form, the app collects and shares nothing.
