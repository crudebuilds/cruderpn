<h1 align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="96" alt="A root sign over three lines, which are the levels of a stack"><br>
  CrudeRPN
</h1>

A daily RPN calculator for Android with a modern interface, real fractions and roots, and a stack to work on with finger or pen.

<p align="center"><img src="docs/film.gif" width="320" alt="The app in 36 seconds: 1 Enter 3 ÷ gives a third and 8 √ gives 2√2, Eval makes a decimal of it and holding ÷ leads back, holding + shows the sum of the stack, a key works on a chosen level, a pen moves one level and crosses out another, sin of 30 is ½, and x² − 9 is factored"></p>

- The stack is on top and shows maths as it is written: fractions with a bar, roots with a roof, powers raised
- Exact by default: 1 ENTER 3 ÷ is a third, 8 √ is 2√2. **Eval** works out a formula, exactly, and then makes a decimal of it. Holding **÷** leads back
- Hold + to see the sum of the whole stack, or × for the product. Letting go takes it, moving away doesn't
- Hold 3 for π, and x for the = of an equation: 2 x = 78, then Solve. A small sign on a key says what holding it does
- **C**, **M** and **L** beside the tools: a tap uses the last constant, macro or function again, and the key shows which one. Holding opens the list
- Constants: π, e and three values of your own, A, B and C. Hold **C** to keep what you have typed, or a level of the stack
- Macros: keys such as Enter, Enter, + that run with one tap. Hold **M** for all of them, to make a new one, and to share them as text
- A filter: the magnifier beside the function groups finds a function by its name or sign, such as asin or √
- A worksheet shows every step that led to the stack, such as 14.7 − 2.2 = 12.5. Share it as a picture as in print, as Markdown with LaTeX, or as text that the app takes back in with its steps. Text and Markdown can be looked at and changed before they are sent. A tap on a step puts its result on the stack again. The stack alone goes into a table
- Everything can be dragged (see below)
- Functions in three groups under **f(x)**: sin, cos, tan, ln, log and their inverses, in degrees or radians; algebra by Symja, with simplify, expand, factor, solve, derivative and integral; percent and other numbers
- 30 sin is ½ and 45 sin is √2/2. What has no such value is a decimal, and holding **÷** shows where it came from. π and e are constants
- Percent keys for daily use: %, +%, −%, percent change, percent of a total, round to two places
- Undo and redo for up to 100 steps, hardware keyboard, screen reader labels
- Light, dark or as the phone is set, in the phone's own colours from Android 12 on, or Oil field, in petrol and sulphur yellow; phones, tablets and landscape
- Work goes on where it stopped: the stack, the line, and every step to undo are saved at once, also if the phone goes out
- **Clear** empties the line, or the stack if the line is empty. Undo brings it back
- Several numbers on one line, with Space between them: 1 Space 3 + is 4
- RPN is the default. For those who don’t know it, a setting switches to the regular way, 2 + 3 =, with the results on the same stack
- Two key layouts, Classic RPN (a wide Enter on the left above the digits) and Modern (Enter at the bottom), and both can be changed: drag any key to any place, or swap in others
- Negative numbers are slightly red, if you like
- Settings for the theme, red for negative numbers, decimal places, the layout, and vibration
- Tips in the settings for what isn’t to be seen at once, such as putting a value in between
- Android 10 or later
- No permissions, no ads, and no internet access

## Drag and drop

Hold an item until it lifts, then drop it:

| Drag | Onto | Does |
|---|---|---|
| A stack level | Anywhere else on the stack | Moves it there |
| | A key, such as √ | Uses that key on this level alone |
| | The entry line | Opens it for editing |
| | C | Keeps it as A, B or C |
| | The bin, which appears while you drag | Removes it |
| | Another app | Inserts it as text |
| A key | A stack level | Uses the key on that level |
| What is being typed | The stack | Inserts it there |
| Text from another app | The stack | Puts it on the stack |

The line below the stack says what letting go would do. Swiping a level sideways with a finger removes it.

A tap on a level selects it, and keys then work there as if it were the bottom of the stack. With 1, 3 and 5 on the stack and 3 selected, ⌫ leaves 1 and 5, and + leaves 4 and 5.
To put a value in between, type it and tap the level it should follow. A second tap, a tap beside it or Clear ends the selection.

A double-tap on a level makes it a small field in its place: Enter keeps the change, and Clear or a tap beside it brings the old value back.

## Pen

On the stack a pen needs no holding: move it up or down on a level to pick that up, and drop it as above. Draw a line through a level, or scribble on it, to delete it. The eraser end
does the same with a touch. The line being typed can be crossed out too. To scroll the stack, use a finger.

On the keys a pen presses them like a finger, and the hand that holds it presses nothing.

## Numbers

A number typed with a decimal point stays a decimal, and so does everything calculated from it. The value underneath is still
exact: 1. ENTER 3 ÷ 3 × gives 1. Decimals of values such as √2 keep at least 15 digits; the display shows 12.

## Specification

[SPEC.md](SPEC.md) says what the app does, in numbered requirements. A change starts there. Its tables of keys and results are run as tests, and the build fails if a requirement has no test.

## Building and contributing

Needs JDK 17 or later and the Android SDK (platform 37.1).

    ./gradlew :app:assemblePreview        # app/build/outputs/apk/preview/app-preview.apk
    ./gradlew :core:test :app:testDebugUnitTest

- [docs/DEVELOPER.md](docs/DEVELOPER.md): where to begin, where things are, and how the pictures are made
- [CONTRIBUTING.md](CONTRIBUTING.md): how to change something, all checks, and recipes such as adding a key
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): the parts, where state lives, and why things are as they are
- [docs/RELEASING.md](docs/RELEASING.md): how a version gets out
- [CHANGELOG.md](CHANGELOG.md): what is new in each version

All words of the app are in `app/src/main/res/values/strings.xml`, ready to be translated.

## Licences

CrudeRPN is GPL-3.0-or-later. It is built on Symja (LGPL-3.0, with some parts under the GPL-3.0), latex-renderer (MIT), Jetpack Compose and Kotlin (Apache-2.0),
the KaTeX fonts (SIL Open Font License) and what those need themselves. The app lists every part with its licence under Settings → Licences. The texts are in [legal](legal).
