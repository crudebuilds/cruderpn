# Stylo RPN

A daily RPN calculator for Android in the spirit of the HP 48G, without the scientific keys. Pen input is planned next.

- Unlimited stack, separate command line, undo for up to 100 steps
- Exact fractions: 1 ENTER 3 ÷ is 1/3, and **a/b** switches level 1 between fraction and decimal
- Percent menu: `%`, `+%`, `−%`, change, share of total, round to cents
- Three memories, A, B and C
- Formulas: `'` starts one, such as 1/3+1/4 or 2(A+1), and EVAL works it out
- Hardware keyboard support; hold the display to copy level 1
- No permissions, no network, no ads, no third-party libraries beyond Kotlin's own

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
