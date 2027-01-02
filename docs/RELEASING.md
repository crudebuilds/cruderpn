# Releasing

1. Raise `versionName` and `versionCode` in `app/build.gradle.kts`, also from one candidate to the next: `0.8-rc1`, `0.8-rc2`, then `0.8`.
2. Give `CHANGELOG.md` a section `## 0.8` with what changed for the people who use the app. It becomes the text of the release and of its candidates.
3. If the app looks different now, make the film in the README anew with `docs/film.sh`, and the pictures for the stores with `docs/store.sh`. What happens in them is in `FilmTest.kt` and `StoreTest.kt`.
4. Merge that into `main`. Then, on GitHub: Actions, Release, Run workflow.

The workflow runs every check, unless the same files have passed in the last seven days, builds the app, signs it and publishes it with its SHA-256 sum, under a new tag such as `v0.8-rc1`. A candidate is marked as a pre-release.
It stops if there is such a tag already, or if the changelog says nothing about the version.

The app is built in one job and signed in another. The build runs the code of every library and plugin it uses, and one that was hijacked could steal a key it can see.
The job that signs runs nothing but the tools of GitHub, Android and Java. Keep it that way: no Gradle, and no actions but GitHub's own.

If only the signing failed, for example because a secret is wrong, "Re-run failed jobs" on the page of the run repeats just that.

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

Under "Deployment branches and tags" of the environment, allow only `main`. Then nothing but what was merged there can use the key.

Never put `release.jks` into the repository. `.gitignore` keeps it out.

To build a signed release on your own computer, use Build, Generate Signed App Bundle or APK in Android Studio.

## Google Play

Google takes a bundle (`.aab`) instead of an app file. Every run of the Release workflow keeps one, called `google-play`, at the bottom of its page under Actions.

For a new app Google makes a key of its own. Under Play app signing, choose "Change key" and give it a copy of the one from above. That only works before the app gets to open testing or production.
Then the app from Google Play and the one from GitHub are signed alike, and each can update the other.

The texts and pictures for the store page are in `fastlane/metadata/android/en-US`. `docs/store.sh` makes the pictures anew from the app itself, after its look has changed. The banner is drawn by `docs/banner.py`.

Settle the price before the app is first published: Google never lets a free app become a paid one, only the other way round.

The privacy policy that Google asks for is `PRIVACY.md`, and the settings of the app lead to it, which Google asks for too. In the Data safety form, the app collects and shares nothing.

Someone with a new personal account needs a closed test first, with at least 12 people who take part for 14 days without a break.

## F-Droid

F-Droid takes apps that have been developed in public for at least 6 months, which is the end of June 2027 here, or that already have users. It builds them from the source itself.
Its scanner finds nothing to object to. Ask for the app to be included with a merge request at [fdroiddata](https://gitlab.com/fdroid/fdroiddata), and set `Binaries` and `AllowedAPKSigningKeys` there:
then F-Droid compares its own build with the one from GitHub and hands that out, signed with the key from above.
Before asking, see whether two builds of the same source are equal. With AGP 9.5.3 the order of two interfaces of `ApfloatHelper$2` in `classes.dex` is left to chance, and nothing else.
