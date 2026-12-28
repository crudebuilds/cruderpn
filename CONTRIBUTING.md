# Contributing

## The order of things

1. **Spec.** [SPEC.md](SPEC.md) says what the app does. Change or add a requirement there first.
2. **Test.** Tag it with the requirement, `@Spec("KEY-1")`, or add a line to a table in the spec, which runs as a test. A requirement without a test fails the build.
3. **Code.** Where it belongs is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

Then add a line to [CHANGELOG.md](CHANGELOG.md) if people will notice the change.

## Checks

You need JDK 17 or later and the Android SDK with platform 37.1. These are the commands that CI runs:

| | |
|---|---|
| `./gradlew spotlessApply` | Formats the code |
| `./gradlew :core:test` | The calculator, in seconds |
| `./gradlew :app:testDebugUnitTest` | State, saving, pen and every screen, on a simulated phone. No device needed |
| `./gradlew :app:lintPreview` | Android's own checks |
| `./gradlew :smoke:connectedPreviewAndroidTest` | The finished app, on a connected phone or an emulator. **It removes the test version (`io.github.crudebuilds.cruderpn.test`) from that phone afterwards, with everything in it** |

The interface tests leave pictures of every screen in `app/build/screens`. Look at them after a change to the interface.

`./gradlew :app:assemblePreview` builds the app as it would be released, to try it out. It installs beside a released version. It is signed with the debug key of
the computer it was built on, so one from another computer only installs after the first was removed. To sign alike on several computers, put the same key as `preview.jks` into the
folder of the project. A copy of `~/.android/debug.keystore` will do. Git ignores the file, and it must never get into the repository.

## Recipes

**A new key.** Add it to `Key` in `core`. The compiler then asks for what it does (`Arithmetic` or `Calculator`) and for its look (`KeyLooks`). Its word goes to `strings.xml`.
Everyone can put it on their board from "Arrange the keys"; to have it there from the start, change `Board` without changing the number of places.

**A new setting.** Add it to `Settings` with a default, and to `SettingsPage`.

**A new action.** Add it to `Action`. `CalcModel.on` then doesn't compile until it is handled.

**A new word for the pen.** Shapes are in `core/pen/Shapes.kt`. `PenReaderTest` prints how often each example is read correctly.

**A new library.** The page of licences finds it by itself, and a licence that isn't allowed in `app/build.gradle.kts` stops the build. If the licence is MIT or BSD, add the text from
the library's own repository, with the names of its authors, to `legal/licenses/MIT.json` or `BSD-3-Clause.json`. If it brings a `NOTICE` file, that goes to `Apache-2.0.json`. A test asks for both. Code, fonts or pictures copied in from elsewhere get a file in
`legal/libraries`.

**A translation.** Copy `res/values/strings.xml` to `res/values-xx/`.
