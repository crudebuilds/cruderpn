# Releasing

1. Raise `versionName` and `versionCode` in `app/build.gradle.kts`.
2. Give `CHANGELOG.md` a section `## 0.5` with what changed for the people who use the app. It becomes the text of the release.
3. Merge that, then tag it: `git tag v0.5 && git push origin v0.5`.

The Release workflow runs every check, builds the signed app and publishes it with its SHA-256 sum. It stops if the tag, the version and the changelog don't agree.

## Once, before the first release

Make a key, and keep a copy in a safe place. **Android only accepts an update signed with the same key. If it is lost, everyone has to remove the app, and loses their stack.**

    keytool -genkeypair -keystore release.jks -alias stylo -keyalg RSA -keysize 4096 -validity 20000
    base64 -w0 release.jks

In the repository on GitHub, make an environment called `release` (Settings, Environments) and give it four secrets:

| Secret | |
|---|---|
| `STYLO_KEYSTORE_BASE64` | What the second command printed |
| `STYLO_KEYSTORE_PASSWORD` | The password of the file |
| `STYLO_KEY_ALIAS` | `stylo` |
| `STYLO_KEY_PASSWORD` | The password of the key |

Never put `release.jks` into the repository. `.gitignore` keeps it out.

To build a signed release on your own computer, set `STYLO_KEYSTORE` to the path of the file and the other three as above, then run `./gradlew :app:assembleRelease`.
