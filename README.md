# CrudeRPN

A daily RPN calculator for Android with a modern interface, real fractions and roots, and handwriting.

- The stack is on top and shows maths as it is written: fractions with a bar, roots with a roof, powers raised
- Exact by default: 1 ENTER 3 ÷ is a third, 8 √ is 2√2. The **½ .5** key switches level 1 between exact and decimal
- Hold + to see the sum of the whole stack, or × for the product. Letting go takes it, moving away doesn't
- **C**, **M** and **L** beside the tools: a tap uses the last constant, macro or function again, and the key shows which one. Holding opens the list
- Constants: π, e and three values of your own, A, B and C. Hold **C** to keep what you have typed, or a level of the stack
- Macros: keys such as Enter, Enter, + that run with one tap. Hold **M** for all of them, and to make a new one
- A filter: the magnifier beside the function groups finds a function by its name or sign, such as asin or √
- Share the stack as a worksheet: a picture as in print, or text to go on with, here or in a table
- Everything can be dragged (see below)
- Functions in three groups under **f(x)**: sin, cos, tan, ln, log and their inverses, in degrees or radians; algebra by Symja, with simplify, expand, factor, solve, derivative and integral; percent and other numbers
- 30 sin is ½ and 45 sin is √2/2. What has no such value is a decimal, and **½ .5** shows where it came from. π and e are constants
- Percent keys for daily use: %, +%, −%, percent change, percent of a total, round to two places
- Undo and redo for up to 100 steps, hardware keyboard, screen reader labels
- Light, dark or as the phone is set, in the phone's own colours from Android 12 on; phones, tablets and landscape
- Work goes on where it stopped: the stack, the line, and every step to undo are saved at once, also if the phone goes out
- **Clear** empties the line, or the stack if the line is empty. Undo brings it back
- Several numbers on one line, with Space between them: 1 Space 3 + is 4
- Two key layouts, Classic RPN (a wide Enter on the left above the digits) and Modern (Enter at the bottom), and both can be changed: drag any key to any place, or swap in others
- Negative numbers are slightly red, if you like
- Settings for the theme, red for negative numbers, the layout, writing with a finger, and vibration
- Android 10 or later
- No permissions, no ads, and no internet access: handwriting is read on the phone and never leaves it

## Drag and drop

Hold an item until it lifts, then drop it:

| Drag | Onto | Does |
|---|---|---|
| A stack level | Anywhere else on the stack | Moves it there |
| | Another level, resting for half a second | Opens a menu with + − × ÷ xʸ between the two |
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

On the keys a pen only presses them. The pen button in the toolbar opens a sheet of paper to write on.
The paper reads digits, x, `+ − × ÷ /`, a decimal point, brackets, fractions with a bar, roots, raised powers and `=`, once the pen rests.

| Stroke | Does |
|---|---|
| Double-tap | ENTER, or a copy of level 1 when nothing is typed |
| Scribble | Drop; erases the ink or the entry line first if there is any |
| Long swipe left | Undo |
| Long swipe up | Swap |

On paper a finger writes too, unless that is switched off in the settings, until a pen comes near. From then on fingers and the palm are ignored. Symbols are matched with the
$P method (Vatavu, Anthony and Wobbrock, 2012), entirely on the device.

## Numbers

A number typed with a decimal point stays a decimal, and so does everything calculated from it. The value underneath is still
exact: 1. ENTER 3 ÷ 3 × gives 1. Decimals of values such as √2 keep at least 15 digits; the display shows 12.

## Specification

[SPEC.md](SPEC.md) says what the app does, in numbered requirements. A change starts there. Its tables of keys and results are run as tests, and the build fails if a requirement has no test.

## Building and contributing

Needs JDK 17 or later and the Android SDK (platform 37.1).

    ./gradlew :app:assemblePreview        # app/build/outputs/apk/preview/app-preview.apk
    ./gradlew :core:test :app:testDebugUnitTest

- [CONTRIBUTING.md](CONTRIBUTING.md): how to change something, all checks, and recipes such as adding a key
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): the parts, where state lives, and why things are as they are
- [docs/RELEASING.md](docs/RELEASING.md): how a version gets out
- [CHANGELOG.md](CHANGELOG.md): what changed

All words of the app are in `app/src/main/res/values/strings.xml`, ready to be translated.

## Licences

CrudeRPN is GPL-3.0-or-later. It is built on Symja (LGPL-3.0, with some parts under the GPL-3.0), latex-renderer (MIT), Jetpack Compose and Kotlin (Apache-2.0),
the KaTeX fonts (SIL Open Font License) and what those need themselves. The app lists every part with its licence under Settings → Licences. The texts are in [legal](legal).
