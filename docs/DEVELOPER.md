# Developer guide

Where to find what, and how to get going. What each part does in detail is in the documents linked here.

## Getting going

You need JDK 17 or later and the Android SDK with platform 37.1. Android Studio brings both.

    git clone https://github.com/crudebuilds/cruderpn.git
    cd cruderpn
    ./gradlew :core:test :app:testDebugUnitTest     # every test that needs no phone
    ./gradlew :app:installPreview                   # puts the test version on a connected phone

On Windows, write `gradlew.bat` instead of `./gradlew`. The test version is called CrudeRPN Test and has a stack of its own, so it can stay beside the released app.

## Where things are

| Path | What |
|---|---|
| `SPEC.md` | What the app does, in numbered requirements. Its tables run as tests |
| `core/` | The calculator in plain Kotlin: stack, line, undo, numbers, algebra |
| `app/` | State, saving, pen and screens |
| `app/src/main/res/values/strings.xml` | All words of the app |
| `app/build.gradle.kts` | The version, and which licences are allowed |
| `gradle/libs.versions.toml` | Every library with its version |
| `smoke/` | Uses the finished app from outside, on an emulator or a phone |
| `fastlane/metadata/android/en-US/` | Texts and pictures for the stores |
| `docs/` | These documents, the film, and the scripts that make the pictures |
| `.github/workflows/` | `check.yml` runs every check, `release.yml` builds, signs and publishes |
| `legal/` | The texts of the licences that the app shows |

## Pictures and film

They are made from the app itself, so that they show what it really does. Nobody has to take a screenshot.

| What | Where | Made by |
|---|---|---|
| Screenshots for the stores | [`fastlane/…/images/phoneScreenshots`](../fastlane/metadata/android/en-US/images/phoneScreenshots) | `docs/store.sh`, as `StoreTest.kt` sets them up |
| Icon for the stores | [`fastlane/…/images/icon.png`](../fastlane/metadata/android/en-US/images/icon.png) | `docs/store.sh`, from the icon of the app |
| Banner for Google Play | [`fastlane/…/images/featureGraphic.png`](../fastlane/metadata/android/en-US/images/featureGraphic.png) | `docs/banner.py`, needs Pillow |
| Film in the README | [`docs/film.gif`](film.gif) | `docs/film.sh`, as `FilmTest.kt` plays it, needs ffmpeg |
| Every screen, to look at after a change | `app/build/screens` | The interface tests |

The screenshots are in `fastlane/` and not here, because F-Droid and the tools for Google Play look for them there. The scripts need a shell, such as Git Bash on Windows.

## From an idea to a release

1. Say in [SPEC.md](../SPEC.md) what should happen, then write the test, then the code. [CONTRIBUTING.md](../CONTRIBUTING.md) has all checks, and recipes for a new key, setting, library or translation.
2. See [ARCHITECTURE.md](ARCHITECTURE.md) for where the code belongs, and why things are as they are. What is saved on people's phones has rules of its own there.
3. Push a branch and open a pull request. `main` only takes one whose checks are green.
4. [RELEASING.md](RELEASING.md) says how a version gets out, to GitHub and to Google Play.
