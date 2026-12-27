# Stylo RPN

A daily RPN calculator for Android with the key layout of the HP 48G, without the scientific functions, and with handwriting.

- The rows of the 48G, with purple and green shift keys. The trigonometry keys are %, Δ% and a/b instead, and alpha is PEN
- Unlimited stack, separate command line with cursor keys, undo for up to 100 steps
- Interactive stack: ▲ picks a level, then PICK, ROLL, ROLLD, DRPN, KEEP, or ⌫ to remove just that level
- Exact fractions: 1 ENTER 3 ÷ is 1/3, and **a/b** switches level 1 between fraction and decimal
- Formulas: `'` starts one, such as 1/3+1/4 or 2(A+1), and EVAL works it out
- Menus: MTH for number functions, PRG for the stack, CST for percent, VAR for the memories A, B, C, X, Y and Z (purple shift stores)
- Hardware keyboard support; hold the display to copy level 1
- No permissions, no network, no ads, no third-party libraries beyond Kotlin's own

## Pen

PEN, or a tap on the display with a pen, opens the writing area. Digits, `+ − × ÷ /`, a decimal point, fractions with a bar, small raised powers and `=` for EVAL are read once the pen rests.

| Stroke | Does |
|---|---|
| Double-tap | ENTER, or DUP when nothing is typed |
| Scribble | DROP; erases the ink or the command line first if there is any |
| Long swipe left | UNDO |
| Long swipe up | SWAP |
| Line through a stack level on the display | Removes that level |

A finger writes too, until a pen comes near. From then on fingers and the palm are ignored. Symbols are matched with the $P method
(Vatavu, Anthony and Wobbrock, 2012), entirely on the device.

## Numbers

A number typed with a decimal point stays a decimal, and so does everything calculated from it. The value underneath is still
exact: 1. ENTER 3 ÷ 3 × gives 1. Results that can't be exact, such as √2, keep at least 15 digits; the display shows 12.

## Build

Needs JDK 17 or later and the Android SDK (platform 36).

    ./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
    ./gradlew test lint

`core` is the calculator itself, in plain Kotlin with no Android code. `app` is the screen and keys.

## Licence

GPL-3.0-or-later. The display font is VT323, under the SIL Open Font License (`licenses/VT323-OFL.txt`).
