# Specification

What CrudeRPN does. A change starts here: first the requirement, then its test, then the code.

- Each requirement has a number, and at least one test marked `@Spec("…")` with it. `SpecTest` fails if one is missing, or if a test names a requirement that isn't here.
- The tables are tests themselves. `SpecTest` types the keys on the left into an empty calculator and compares the stack with the right side, from the highest level to level 1, separated by `;`.
  `!` stands for a message, followed by the stack if it matters. STO:A and RCL:A are the memories. Where the column is headed Steps, it is the lines of the worksheet.

## 1. Principles

- **GEN-1** RPN: values go on a stack, and a key works on what is there. Those who don't know it can switch to the regular way, see REG-1. The stack is on top of the screen, the keys below.
- **GEN-2** The pen is a full way to use the calculator, not an extra. Pressing keys, moving and deleting all work with the pen alone.
- **GEN-3** Everything stays on the phone, unless the person shares it (SHARE-1) or sends a report (GEN-7). The app has no internet permission.
- **GEN-4** Whatever happens, no value is lost: a key that can't work leaves the stack and the line as they were, and says why. That includes mistakes in the app itself.
- **GEN-5** Everything is saved on the phone after every step, so that work goes on exactly where it stopped: the stack, the steps that led to it, the memories, the macros, what C, M and L show, the line with its cursor, the level being edited, every step that undo and redo can reach, and the settings. This holds after the app was closed or updated, or cut off without warning, as by an empty battery. Saved data that can't be read never stops the app.
- **GEN-6** It runs on Android 10 and later, and is made for the newest version. Older phones aren't worth keeping the code back for.
- **GEN-7** If the app fails all the same, it doesn't just disappear: a page says so and shows a report of what went wrong, with the version, the phone and the place in the program. One button copies it, for a bug report, and one puts it into an e-mail to the makers, which the person can read and change before sending it. Nothing is sent by itself. From there the work goes on where it stopped. A fault while the app isn't on the screen is shown the next time it is opened.
- **GEN-8** No value gets so large that it couldn't be drawn or saved any more: one with more than 10,000 parts, or with more than 100 inside each other, such as the sine of x taken fifty times, is called too large, and everything stays as it was.
- **GEN-9** With a screen reader, each level is one item: its number, its value, whether it is selected, and what can be done with it.

## 2. Calculating

- **CALC-1** Whole numbers and fractions are calculated exactly. Numbers typed with a decimal point are shown as decimals, and so is what becomes of them, also beside a letter. All this happens at once, without the algebra system.

| Keys | Stack |
|---|---|
| `12 ENTER 30 +` | `42` |
| `1 ENTER 3 ÷ 1 ENTER 4 ÷ +` | `7/12` |
| `0.1 ENTER 0.2 +` | `0.3` |
| `1. ENTER 3 ÷ 3 ×` | `1` |
| `2 ENTER 10 xʸ` | `1024` |
| `9 √` | `3` |
| `119 ENTER 19 −%` | `96.39` |
| `100 ENTER 19 +%` | `119` |
| `80 ENTER 100 Δ%` | `25` |
| `200 ENTER 50 %of` | `25` |
| `200 ENTER 15 %` | `30` |
| `1.035 ENTER 30 xʸ` | `2.8067937047` |
| `19.995 .00` | `20` |
| `7 ENTER 5 +/− +` | `2` |
| `1 ENTER 3 ÷ 1/x` | `3` |
| `17 ENTER 5 MOD` | `2` |
| `7.25 FRACTION` | `0.25` |
| `7.5 WHOLE` | `7` |
| `3 ENTER 8 MIN` | `3` |
| `4 +/− ABS` | `4` |
| `2 ENTER 0.5 xʸ` | `1.41421356237` |
| `1.5E3 ENTER` | `1500` |
| `5 x²` | `25` |
| `1 ENTER 2 ÷ 3 ENTER 4 ÷ ×` | `3/8` |
| `x ENTER` | `x` |

- **CALC-2** Roots stay roots and are simplified. Eval works out what is left to work out on level 1, exactly. If nothing is, it makes a decimal of it. Holding ÷ leads back, to what the decimal was or to the fraction that it is. The tables here call that `½`.

| Keys | Stack |
|---|---|
| `8 √` | `2√2` |
| `2 √` | `√2` |
| `1 ENTER 2 ÷ √` | `√2/2` |
| `9 ENTER 4 ÷ √` | `3/2` |
| `2. √` | `1.41421356237` |
| `12 ENTER 25 ÷ √` | `2√3/5` |
| `2 √ EVAL` | `1.41421356237` |
| `2 √ EVAL ½` | `√2` |
| `1 ENTER 3 ÷ EVAL` | `0.333333333333` |
| `1 ENTER 3 ÷ EVAL ½` | `1/3` |
| `0.75 ½` | `3/4` |
| `0.75 EVAL` | `0.75` |
| `π EVAL` | `3.14159265359` |
| `() () 1 + 2 () ÷ 4 ENTER EVAL` | `3/4` |
| `() () 1 + 2 () ÷ 4 ENTER EVAL EVAL` | `0.75` |
| `() () 1 + 2 () ÷ 4 ENTER EVAL EVAL ½` | `3/4` |
| `x ENTER 7 ENTER 2 ÷ a=b EVAL` | `7/2` |
| `x ENTER 7 ENTER 2 ÷ a=b EVAL EVAL` | `3.5` |

- **CALC-3** Expressions can be typed with brackets. They stay as they are until Eval works them out.

| Keys | Stack |
|---|---|
| `() 1 ÷ 3 + 1 ÷ 4 ENTER` | `1/3+1/4` |
| `() 1 ÷ 3 + 1 ÷ 4 EVAL` | `7/12` |
| `2 () 3 + 4 () EVAL` | `14` |
| `() √ 2 () × 3 ENTER` | `√2×3` |
| `() √ 8 ENTER` | `√8` |
| `() 3 + 4 () ENTER 2 ×` | `14` |
| `() ⌫ 5 ENTER` | `5` |
| `() ENTER` |  |
| `12 +/− +/− +/− ENTER` | `−12` |
| `2 x [=] 7 8 ENTER` | `2x=78` |
| `2 x [=] 7 [=] 8 +/− ENTER` | `2x=−78` |
| `2 x ENTER 78 ENTER [=]` | `2x=78` |
| `1E5 +/− ENTER` | `0.00001` |
| `() 5 − 3 +/− ENTER` | `5−(−3)` |

- **CALC-4** The usual stack keys, undo, redo and three memories, A, B and C.

| Keys | Stack |
|---|---|
| `1 ENTER 2 SWAP` | `2 ; 1` |
| `1 ENTER 2 ENTER 3 ROT` | `2 ; 3 ; 1` |
| `1 ENTER 2 OVER` | `1 ; 2 ; 1` |
| `1 ENTER ENTER` | `1 ; 1` |
| `1 ENTER 2 ENTER ⌫` | `1` |
| `1 ENTER 2 + UNDO` | `1` |
| `1 ENTER 25 CANCEL UNDO ENTER` | `1 ; 25` |
| `1 ENTER 2 + UNDO REDO` | `3` |
| `125 LEFT ⌫ ENTER` | `15` |
| `5 STO:A CLEAR RCL:A 1 +` | `6` |
| `() RCL:A` |  |

- **CALC-5** Problems are named in words, and the values stay.

| Keys | Stack |
|---|---|
| `5 ENTER 0 ÷` | `! DIVISION_BY_ZERO ; 5` |
| `+` | `! EMPTY_STACK` |
| `5 ENTER +` | `! NEEDS_VALUES 2 ; 5` |
| `x ENTER 0 ÷` | `! DIVISION_BY_ZERO` |
| `RCL:A` | `! EMPTY_MEMORY A` |
| `0.123456789123 ENTER 7 ÷ ½` | `! NO_FRACTION` |
| `x ENTER 2 a=b 3 a=b` | `! ALREADY_EQUATION` |
| `x ENTER x − 1 + SOLVE` | `! NEEDS_LETTER` |
| `5 ENTER SOLVE` | `! NEEDS_LETTER ; 5` |
| `x ENTER x a=b SOLVE` | `! ALWAYS_TRUE` |
| `x ENTER ENTER 1 + a=b SOLVE` | `! NO_SOLUTION` |
| `x ENTER 2 a=b STO:C () RCL:C + 1 ENTER EVAL` | `! ALREADY_EQUATION` |
| `9 10ⁿ () 2 () ENTER` | `! UNREADABLE` |
| `UNDO` | `! NOTHING_TO_UNDO` |

- **CALC-6** Text from elsewhere can be pasted, with a decimal comma too. White space and new lines separate values, so that a column of a table becomes levels. Next to a sign or between brackets a space means nothing: `x + 1` is one value. The comma in `root(3,2)`, or in min, max and mod, is no decimal one.

- **CALC-7** Space separates numbers on the line, so that several can be typed in one go. The next key that isn't for typing puts them all on the stack. Space does nothing on an empty line, after another space, or between brackets.

| Keys | Stack |
|---|---|
| `1 SPACE 3 +` | `4` |
| `1 SPACE 3 ENTER` | `1 ; 3` |
| `12 SPACE 30 SPACE 2 × +` | `72` |
| `1 SPACE 3 ÷ 1 SPACE 4 ÷ +` | `7/12` |
| `5 SPACE 3 +/− +` | `2` |
| `9 SPACE 16 √ +` | `13` |
| `() 1 + 2 () SPACE 4 ×` | `12` |
| `2 SPACE π` | `2 ; π` |
| `SPACE 5 SPACE SPACE ENTER` | `5` |
| `1 SPACE 3 ⌫ ⌫ 2 ENTER` | `12` |
| `() 1 SPACE + 2 ENTER` | `1+2` |
| `1 SPACE 3 + UNDO ENTER` | `1 ; 3` |

- **CALC-8** Clear empties the line. If that is empty already, it ends a selection, and without one it empties the stack. A level being edited goes back to the stack, the memories stay, and undo brings everything back.

| Keys | Stack |
|---|---|
| `1 ENTER 2 ENTER 34 CLEAR` | `1 ; 2` |
| `1 ENTER 2 ENTER 34 CLEAR CLEAR` |  |
| `1 ENTER 2 ENTER 34 CLEAR CLEAR UNDO` | `1 ; 2` |
| `1 ENTER 2 ENTER 34 CLEAR CLEAR UNDO UNDO ENTER` | `1 ; 2 ; 34` |
| `1 ENTER 3 CLEAR UNDO ENTER` | `1 ; 3` |
| `5 STO:A CLEAR RCL:A` | `5` |

- **CALC-9** Sum and Product work on the whole stack, with the line if something is typed. One undo takes the whole step back.

| Keys | Stack |
|---|---|
| `1 ENTER 2 ENTER 3 ENTER 4 SUM` | `10` |
| `1 SPACE 2 SPACE 3 SPACE 4 PRODUCT` | `24` |
| `1 ENTER 3 ÷ 1 ENTER 4 ÷ SUM` | `7/12` |
| `19.99 ENTER 5 ENTER 3 +/− SUM` | `21.99` |
| `5 DUP DUP SUM` | `15` |
| `5 SUM` | `5` |
| `SUM` | `! EMPTY_STACK` |
| `1 SPACE 2 SPACE 3 SUM UNDO DROP` | `1 ; 2` |

- **CALC-14** Earlier versions had two keys for what Eval does. Macros and layouts that have them keep them, and they work as they did, but nothing offers them any more. One, `=` here, only works out. The other, `½.5`, switches between exact and decimal, both ways.

| Keys | Stack |
|---|---|
| `() 1 ÷ 3 + 1 ÷ 4 =` | `7/12` |
| `() 1 ÷ 3 + 1 ÷ 4 = =` | `7/12` |
| `() 1 ÷ 4 + 1 ÷ 4 ½.5` | `0.5` |
| `1 ENTER 3 ÷ ½.5 ½.5` | `1/3` |
| `0.75 ½.5` | `3/4` |
| `() √ 8 ENTER ½.5 ½.5` | `√8` |

- **CALC-11** sin, cos, tan and their inverses, ln, eˣ, log and 10ˣ. What is a fraction or a simple root is exact. Anything else is a decimal, which turns into the function if ÷ is held. A function of a letter is only written down.

| Keys | Stack |
|---|---|
| `30 SIN` | `1/2` |
| `45 COS` | `√2/2` |
| `60 TAN` | `√3` |
| `180 SIN` | `0` |
| `210 SIN` | `−1/2` |
| `10 SIN` | `0.173648177667` |
| `10 SIN ½` | `sin(10°)` |
| `45. SIN` | `0.707106781187` |
| `90 ENTER TAN` | `! DIVISION_BY_ZERO ; 90` |
| `1 ENTER 2 ÷ ASIN` | `30` |
| `0.5 ACOS` | `60` |
| `45 COS ACOS` | `45` |
| `0.3 ASIN` | `17.4576031237` |
| `2 ENTER ASIN` | `! NOT_REAL ; 2` |
| `1 LN` | `0` |
| `2 LN` | `0.69314718056` |
| `0 EXP` | `1` |
| `2 LN EXP` | `2` |
| `1000 LOG` | `3` |
| `10 ENTER 400 xʸ LOG` | `400` |
| `10 ENTER 400 +/− xʸ LOG` | `−400` |
| `2 ENTER 2000 xʸ LN` | `1386.29436112` |
| `3 TEN_POW` | `1000` |
| `x SIN` | `sin(x°)` |

- **CALC-12** Angles are in degrees until the key that says DEG is tapped. Then it says RAD, and they are in radians. That stays until the key is tapped again, also after a restart, and neither undo nor Clear changes it. What is on the stack keeps its meaning: degrees have their sign, sin(10°), and sin(10) is in radians, also in text from elsewhere.

| Keys | Stack |
|---|---|
| `ANGLE_UNIT 1 SIN` | `0.841470984808` |
| `ANGLE_UNIT 10 SIN ½` | `sin(10)` |
| `ANGLE_UNIT π SIN` | `0` |
| `ANGLE_UNIT 1 ATAN` | `π/4` |
| `90 SIN ANGLE_UNIT UNDO CLEAR 1 SIN` | `0.841470984808` |
| `x SIN ANGLE_UNIT x SIN` | `sin(x°) ; sin(x)` |
| `x SIN SIN` | `sin(sin(x°)°)` |
| `10 SIN ½ SIN` | `0.00303072780066` |

- **CALC-13** π and e are constants with a key. They stay as they are until Eval makes a decimal of them, and are written between brackets and in a field. One's own values can be kept as A, B and C, see LAST-2.

| Keys | Stack |
|---|---|
| `e` | `e` |
| `e EVAL` | `2.71828182846` |
| `e LN` | `1` |
| `() 2 × e ENTER` | `2e` |

- **SEL-1** A tap on a level, with a finger or the pen, selects it at once. Nothing opens. It is marked like a chosen entry in a list, in the colours of the theme, light or dark, and the value stays as easy to read.
- **SEL-2** Keys then work there as if it were level 1, and what is below it stays as it is. So do macros and the memories. TAP:2 stands for a tap on level 2.

| Keys | Stack |
|---|---|
| `1 SPACE 3 SPACE 5 ENTER TAP:2 ⌫` | `1 ; 5` |
| `1 SPACE 3 SPACE 5 ENTER TAP:2 +` | `4 ; 5` |
| `1 SPACE 3 SPACE 5 ENTER TAP:2 4 ×` | `1 ; 12 ; 5` |
| `1 SPACE 3 SPACE 5 ENTER TAP:2 ENTER` | `1 ; 3 ; 3 ; 5` |
| `1 SPACE 3 SPACE 5 ENTER TAP:3 +` | `! NEEDS_VALUES 2 ; 1 ; 3 ; 5` |

- **SEL-3** To put something in between, type it and tap the level it should follow. Or select that level first, type, and press Enter. Until then a line below the level shows the place.

| Keys | Stack |
|---|---|
| `1 SPACE 2 SPACE 3 ENTER 4 TAP:1` | `1 ; 2 ; 3 ; 4` |
| `1 SPACE 3 SPACE 5 ENTER 4 TAP:2` | `1 ; 3 ; 4 ; 5` |
| `1 SPACE 3 SPACE 5 ENTER 4 TAP:2 +` | `1 ; 7 ; 5` |
| `1 SPACE 3 SPACE 5 ENTER TAP:2 4 ENTER 6 ENTER` | `1 ; 3 ; 4 ; 6 ; 5` |

- **SEL-4** The result, or what was put in, is selected next. The selection ends when its value is removed, when a key leaves it on level 1, where keys work anyway, with a second tap, with a tap beside it, the back button, or Clear when nothing is typed, and when a level is moved by hand. Undo brings it back with the stack.

| Keys | Stack |
|---|---|
| `1 SPACE 3 SPACE 5 ENTER TAP:2 + 2 ×` | `8 ; 5` |
| `1 SPACE 3 SPACE 5 ENTER TAP:2 ⌫ 2 ×` | `1 ; 10` |
| `1 SPACE 3 SPACE 5 ENTER TAP:2 + UNDO ×` | `3 ; 5` |
| `1 SPACE 3 SPACE 5 ENTER TAP:2 CLEAR 2 ×` | `1 ; 3 ; 10` |

- **SEL-5** While a level is selected, copy takes the place of share in the tools.
- **EDIT-1** A double-tap on any level, with a finger or the pen, makes it a small field in its place, with its number and its value to edit. Everything else stays where it is. A tap sets the cursor.
- **EDIT-2** While the field is open, keys write into it, signs, roots and brackets included. Enter puts the new value in the place of the old one, as one step that undo takes back. So does any key that can't be written, before it does its own work.
- **EDIT-3** Clear, undo, the back button and a line through the field with the pen close it, and the old value stays. So does a tap beside it: on another level, its number, the empty part of the stack or the line. That tap does nothing else. The old value also stays when Enter finds the field empty. What can't be read is refused, and the field stays open.

## 3. Algebra

- **ALG-1** Symja does what plain arithmetic can't: roots together, letters, equations, factors, derivatives and integrals.

| Keys | Stack |
|---|---|
| `2 √ 2 √ ×` | `2` |
| `2 √ 8 √ +` | `3√2` |
| `8 ENTER 3 ʸ√x` | `2` |
| `2 ENTER 3 ʸ√x` | `root(3,2)` |
| `8 +/− ENTER 3 ʸ√x` | `−2` |
| `2 +/− ENTER 3 ʸ√x` | `−root(3,2)` |
| `3 √ 2 √ MAX` | `√3` |
| `2 √ 2 − ABS` | `2−√2` |
| `3 √ 2 ÷ 270 xʸ` | `1.35915991579E−17` |
| `2 √ 1 +` | `1+√2` |
| `2 x ENTER 1 +` | `2x+1` |
| `5 STO:A CLEAR () RCL:A x ENTER EVAL` | `5x` |
| `2 √ 1.5 +` | `2.91421356237` |
| `2 π ×` | `2π` |
| `4 +/− √` | `2i` |
| `x ENTER 2 xʸ 5 x − 6 + SOLVE` | `x=2 ; x=3` |
| `x ENTER 2 xʸ 5 x − 6 + FACTOR` | `(x−3)(x−2)` |
| `() x + 1 ENTER 3 xʸ EXPAND` | `x^3+3x^2+3x+1` |
| `2 x [=] 7 8 SOLVE` | `x=39` |
| `1.5 x [=] 6 SOLVE` | `x=4` |
| `x ENTER 1.25 ×` | `1.25x` |
| `2 √ EVAL ENTER ROUND2 x ×` | `1.41421356237 ; 1.41x` |
| `ANGLE_UNIT x SIN 1.5 ×` | `1.5sin(x)` |
| `2.25 +/− √` | `1.5i` |
| `2000000000000 +/− FACTOR` | `−2^13×5^12` |
| `x ENTER 3 xʸ d/dx` | `3x^2` |
| `x ENTER 2 xʸ ∫dx` | `x^3/3` |
| `360 FACTOR` | `2^3×3^2×5` |
| `13 FACTOR` | `13` |
| `x ENTER 2 a=b 1 +` | `x+1=3` |
| `2 x ENTER 3 + 7 a=b SOLVE` | `x=2` |
| `2 x ENTER 7 a=b SOLVE EVAL` | `7/2` |
| `x ENTER 2 xʸ 2 − SOLVE` | `x=−√2 ; x=√2` |
| `x ENTER x ×` | `x^2` |
| `x ENTER 2 xʸ 1 − x ENTER 1 − ÷ SIMPLIFY` | `x+1` |
| `2 x ENTER y + 3 a=b SOLVE` | `x=(3−y)/2` |
| `x ENTER 2 xʸ 1 + SOLVE` | `x=−i ; x=i` |
| `x 1/x ∫dx` | `ln(x)` |
| `ANGLE_UNIT x SIN d/dx` | `cos(x)` |
| `ANGLE_UNIT x TAN d/dx` | `sec(x)^2` |
| `10 SIN ½ 1/x 5 MAX` | `csc(π/18)` |
| `ANGLE_UNIT π 6 ÷ SIN` | `1/2` |
| `45 SIN 2 ×` | `√2` |
| `10 SIN ½ x²` | `sin(π/18)^2` |
| `x √ d/dx` | `1/(2√x)` |
| `3 STO:A () RCL:A × 2 EVAL` | `3 ; 6` |

- **ALG-4** No answer is better than a wrong one. What Symja answers is worked out with plain numbers and has to be worth as much as the question, an integral has to lead back by its derivative, and a solution has to solve the equation. Otherwise it is tried in another way, what was asked stays as it is, or a message says that there is no answer. What can't be checked is whether there are more solutions: of x² = 2ˣ it finds only some.

| Keys | Stack |
|---|---|
| `π 4 − 2 +/− × √` | `√(−2(π−4))` |
| `2 x ENTER +/− √` | `√(−2x)` |
| `45 +/− √ √ 1/x` | `1/(√(3i)root(4,5))` |
| `x √ 2 x − x² ∫dx` | `4x^3/3−8x^(5/2)/5+x^2/2` |
| `ANGLE_UNIT x SIN SIN ∫dx` | `! NO_ANSWER` |
| `() x xʸ 2 ÷ x ENTER 0 a=b SOLVE` | `! NO_SOLUTION` |
| `ANGLE_UNIT x COS x a=b SOLVE` | `x=0.739085133215161` |
| `x ENTER 3 xʸ 5 π × + SOLVE` | `x=−2.50441689942803 ; x=1.25220844971401−2.16888865657173i ; x=1.25220844971401+2.16888865657173i` |

- **ALG-2** Algebra runs in the background. Keys pressed meanwhile are kept and follow in order.
- **ALG-3** A calculation that takes too long is stopped with a message, and the next one works again, an integral too.

## 4. Showing

- **SHOW-1** Values look as they do in print: fractions with a bar, roots with a roof, powers raised.
- **SHOW-2** Light and dark, chosen in the settings or by the phone, with the phone's own colours where it has them. A third theme, Oil field, has colours of its own: petrol, sulphur yellow and crude black. All are as easy to read.
- **SHOW-3** Every key is on the screen and at least 44 × 36 dp, on small phones, tablets and in landscape. Where a window is too small for that, the keys scroll.

- **SHOW-4** Negative values on the stack are slightly red. That goes by the value, not the sign: 1 − √5 is, 5 − 1 is not, and what has a letter or is an equation never is. The minus sign always stays, so nothing depends on seeing the colour. It can be switched off.
- **SHOW-5** Where there is more than fits, a slim bar says so: beside the stack, the keys, the lists of C, M and L, a long macro and the settings.
- **SHOW-6** An empty stack is just empty: no text takes its place, and a key that finds nothing there does nothing, without a message.
- **SHOW-7** Decimals show up to 12 digits. A setting rounds them to a number of places instead, from 0 to 6, which are then always there: 1.22444545 shows as 1.22 and 12.5 as 12.50. Whole numbers, fractions and roots stay what they are. What would become nothing, or has more digits than fit, is still shown: 0.00123 as 1.23 × 10⁻³. Only the look changes: calculating, editing, copying and sharing as text go on with all digits.

## 5. Pen

- **PEN-1** Moving the pen up or down on a level picks it up at once, without holding. Everything in section 6 can then be done with it.
- **PEN-2** A line through a level with the pen, or a scribble on it, deletes that level. The line is visible while it is drawn.
- **PEN-3** The eraser end of a pen deletes the level it touches.
- **PEN-4** The same on the line being typed, which it clears (a level being edited goes back to the stack).
- **PEN-5** A short slip of the pen does nothing. A tap selects a level, as with a finger. Whatever the pen deletes, undo brings back.
- **PEN-6** On the keys a pen is a finger: it presses them, also when it slips a little. The hand that holds it presses nothing.

## 6. Drag and drop

A finger holds an item to pick it up. A pen doesn't need to (PEN-1).

- **DRAG-1** Dragging a level rearranges the stack: a line shows where it would go, and letting go puts it there, however long it has rested on the way. Over its own place nothing happens.
- **DRAG-2** A level dropped on a key uses that key on it alone. A key dropped on a level does the same. Keys that only type take no level.
- **DRAG-3** A level dropped on the line opens it for editing. While a level or the line is dragged, a wide bin takes the place of the tools.
- **DRAG-4** A level dropped on C can be kept as A, B or C, see LAST-2.
- **DRAG-5** Text from another app can be dropped on the stack, and levels can be dropped on other apps.
- **DRAG-6** What is being typed isn't touched by a drop somewhere else.
- **DRAG-7** Swiping a level sideways with a finger removes it.
- **DRAG-9** What is being typed can be dragged from the line into any gap of the stack, which puts it in there. The pen pulls it up at once.
- **DRAG-10** While something is over the stack, the line below says what letting go would do: which level it becomes, with the same number in the gap, or what the key would make of the level.

## 7. Keys

- **KEY-1** There are two layouts. *Classic RPN*, the one at first, has a wide Enter on the left above the digits, with the signs down the right and Clear at the bottom left. *Modern* has Enter at the bottom. Both have Space and Clear.
- **KEY-2** Every key on both layouts and in each group of functions can be moved or replaced, by dragging or by tapping. Each of them can be set back on its own.
- **KEY-3** f(x) always stays in its place, so no arrangement can lock anything away. While the functions are in front it says 123, and leads back.
- **KEY-4** A hardware keyboard works too, also in the macro editor.
- **KEY-5** An update may change a layout that was never arranged, but not one that was.
- **KEY-6** Holding + adds up the whole stack, holding × multiplies it. With a level selected, that is from there up. While the key is held, everything that takes part is highlighted and the result is shown, and only letting go carries it out. Moving away drags the key instead, and changes nothing. Both are also keys of their own that can be placed.
- **KEY-7** A key can be felt at the moment it is touched, unless that is switched off, here or for the whole phone. If it is the phone, or if it has no motor for that, the setting here says so.
- **KEY-8** The functions come in three groups: angles and logarithms, algebra, and percent with other numbers. Tabs beside the 123 key switch between them, and the group that was used last is in front the next time. The last row is the same in all three.
- **KEY-9** The magnifier beside the tabs opens a filter over the functions of all groups, and whatever else works on the stack. It leaves those with a name or a sign where a word begins with what is typed, or, if there are none, where it is anywhere. So *sin* finds sin and sin⁻¹, but not cosine, and *asin* finds sin⁻¹. The phone's keyboard doesn't cover them, and what doesn't fit scrolls. Done on that keyboard uses the function if only one is left. The cross, the back button and a function that was used end the filter.
- **KEY-10** Holding 3 gives π at once, just as the π key would, also between brackets and in a field. The 3 itself isn't typed then. A small π on the key says so.
- **KEY-11** Holding x writes the = of an equation, so that it is typed as it is read: 2, x, =, 7, 8. The tables here call that `[=]`. On an empty line it makes an equation of levels 2 and 1, as a=b does. A small = on the key says so.
- **KEY-12** Holding ÷ shows the exact value, as holding + shows the sum, and letting go takes it. It is for one value, so only that level is highlighted. A small ½ on the key says so, and that is a key of its own too.

### Constants, macros, the last function

- **LAST-1** Left of the tools are three keys: C for constants, M for macros, L for functions. A tap uses the last one again, and the key shows which one that is. Holding opens the list. So does a tap as long as there is no last one. In each list, what was used last is on top. If that is gone, the one before it takes its place on the key.
- **LAST-2** The list of C has π, e and what is kept as A, B and C. Below them, what is typed can be kept as one of the three, or else the selected level, or level 1. It takes the place of what was there. Undo takes that back.
- **LAST-3** The list of L has the last eight functions. What is at hand anyway doesn't count: the keys of the layout, and what holding one of them does, such as Σ on +. The last ones are still there the next time.

## 8. Macros

- **MAC-1** A macro is a list of keys that work as if they were pressed one after the other: Dup, Dup, Σ makes 15 out of 5, and Enter, Enter, + makes 10, because Enter without anything typed copies level 1. What is being typed is a value of its own, so a macro that begins with 19 doesn't turn 5 into 519. Undo, redo and the cursor keys can't be in one.
- **MAC-2** A macro is one step for undo. If one of its keys can't work, nothing changes at all, and the reason is given.
- **MAC-3** Macros are in the list of M, see LAST-1. A tap runs one, the pencil beside it opens it for editing, and new ones begin there. A name is optional; without one the keys themselves are shown.
- **MAC-4** In the editor the keys of all boards are added where the cursor is, and ⌫ takes the one before it away. What the macro would do to the stack as it is now is shown all the time, and the stack stays as it is. It begins with the digits and signs in front; f(x) and 123 switch between the boards as often as needed. Done leads back to the calculator, where M has the macro ready.
- **MAC-5** Every change to a macro is saved at once. An empty one goes away by itself. A deleted one can be brought back right after, from the same list.
- **MAC-6** An update keeps every macro. A key that was in one once goes on doing the same, even if it no longer has a place on a board.
- **MAC-7** All macros can be shared as text, from the list of M. Each has a line with its name and its keys, so it can be read, and written by hand: `VAT: 1 9 PCT_ADD`. The text shared with the app, as in SHARE-5, puts those macros at the end of the list that aren't there yet, and says how many. None is overwritten. If a line can't be read, nothing is added, and the app says so.

## 9. Sharing

- **SHARE-1** The stack can be handed to another app as a worksheet: a picture of the whole of it as in print, in the order of the screen. The person picks the app, and only that one can read the picture. If there is no space for the picture, the app says so.
- **SHARE-2** The worksheet is shown before anything is sent. It is always dark on white, whatever the screen looks like, and carries the date and, if one is typed, a title.
- **SHARE-3** Values too wide for the sheet become smaller until they fit. Nothing is cut off.
- **SHARE-4** The stack can also be shared as text to go on with, one value on each line, so that a table gets a column. Fractions, roots and formulas stay what they are. Decimals that don't end have 15 digits, three more than the screen.
- **SHARE-5** Text that is shared with the app goes on the stack, below what is there, in one step that undo takes back. What was shared by SHARE-4 gives the same stack again. The same text isn't taken twice when the app is opened again or the phone is turned, and none is lost while the app is still starting.

- **SHARE-6** The worksheet can show the steps too, which is what it does where there are any: each calculation that led to what is on the stack, one line for each, in the order they were made, and the stack below. Moving, copying, typing and changing a sign are no steps, and neither is what was undone or isn't needed for what is there now. What says nothing, such as 1/3 = 1/3, is left out. ≈ says that the result is rounded, ⇒ that one equation follows from another. The last 100 are kept.

| Keys | Steps |
|---|---|
| `4.2 ENTER 3.5 × 2.2 −` | `4.2 × 3.5 = 14.7 ; 14.7 − 2.2 = 12.5` |
| `1 ENTER 2 + 5 ENTER 4 + SWAP DROP 2 ×` | `5 + 4 = 9 ; 9 × 2 = 18` |
| `2 ENTER 3 + 5 ENTER 4 + UNDO ⌫ 2 ×` | `2 + 3 = 5 ; 5 × 2 = 10` |
| `1 ENTER 3 ÷` |  |
| `1 ENTER 3 ÷ 1 ENTER 4 ÷ +` | `1/3 + 1/4 = 7/12` |
| `6 ENTER 4 ÷ 5 +/− ×` | `6 / 4 = 3/2 ; 3/2 × (−5) = −15/2` |
| `1 ENTER 2 + 5 ÷` | `1 + 2 = 3` |
| `1 ENTER 2 + +/− 5 ×` | `1 + 2 = 3 ; −3 × 5 = −15` |
| `1 ENTER 2 + ENTER ×` | `1 + 2 = 3 ; 3 × 3 = 9` |
| `12.5 ENTER 3 ENTER 4 +/− SUM` | `12.5 + 3 − 4 = 11.5` |
| `2 ENTER 3 ENTER 4 PRODUCT` | `2 × 3 × 4 = 24` |
| `12.5 ENTER 7 ÷` | `12.5 / 7 ≈ 1.78571428571429` |
| `119 ENTER 19 −%` | `119 × (1−19/100) = 96.39` |
| `100 ENTER 19 +%` | `100 × (1+19/100) = 119` |
| `200 ENTER 15 %` | `200 × 15/100 = 30` |
| `80 ENTER 100 Δ%` | `(100−80)/80 × 100 = 25` |
| `200 ENTER 50 %of` | `50/200 × 100 = 25` |
| `9 √ 3 xʸ` | `√9 = 3 ; 3^3 = 27` |
| `8 ENTER 3 ʸ√x` | `root(3,8) = 2` |
| `2 √ EVAL` | `√2 ≈ 1.4142135623731` |
| `2 √ EVAL ½` |  |
| `3.14159 .00` | `3.14159 ≈ 3.14` |
| `17 ENTER 5 MOD` | `mod(17,5) = 2` |
| `3 ENTER 8 MAX` | `max(3,8) = 8` |
| `7.25 WHOLE` | `trunc(7.25) = 7` |
| `30 SIN` | `sin(30°) = 1/2` |
| `1 ENTER 2 ÷ ASIN` | `180asin(1/2) / π = 30` |
| `7 STO:A CLEAR () RCL:A + 1 EVAL` | `7 + 1 = 8` |
| `x x² DIFF` | `diff(x^2,x) = 2x` |
| `2 x INTEGRATE` | `int(2x,x) = x^2` |
| `x ENTER 1 + x² EXPAND` | `(x+1)^2 = x^2+2x+1` |
| `2 x ENTER 78 a=b SOLVE EVAL 3 ×` | `2x = 78 ⇒ x = 39 ; 39 × 3 = 117` |
| `2 x ENTER 1 + 79 a=b 1 − 2 ÷` | `(2x+1) − 1 = 79 − 1 ⇒ 2x = 78 ; 2x / 2 = 78 / 2 ⇒ x = 39` |
| `x x² 4 − SOLVE` | `x^2 − 4 = 0 ⇒ x = −2, x = 2` |

- **SHARE-7** With the steps, the text begins with the title and the date, has a number in front of each step, and ends with "Stack:" and the values as in SHARE-4, so it can be read in any chat. Shared with the app, as in SHARE-5, it brings back both the stack and the steps.
- **SHARE-8** For notes and papers, the worksheet can be shared as Markdown with LaTeX: `1. $14.7 - 2.2 = 12.5$`. That is for reading only. It isn't taken back in.
- **SHARE-9** A tap on a step puts its result on the stack and leads back to the calculator.
- **SHARE-10** Text and Markdown open on a page of their own before anything is sent, as they will go out, to the letter. There they can be changed like any text, without any formatting, and then copied or shared. A changed text that the app wouldn't take back in as the same worksheet can be sent all the same, but the page says so. Something added above the steps does no harm. Back leads to the worksheet, and what was changed is still there the next time, unless the worksheet has got another title or other steps, or was left.

## 10. Settings

- **SET-1** The way of calculating (REG-1), decimal places, red for negative values, layout, vibration, theme and the phone's colours, except for Oil field, can be set, take effect at once and are kept.
- **SET-2** Information about the app has a page of its own, at the end of the settings. It shows the version with the number of its build. It leads to an e-mail to the project, which names that version, to the website, to the source code and to the privacy policy, or says the address if the phone has no app for it, and to a page with everything the app is built from. The app asks for no money, and only hints at Lichess and Wikipedia as worth supporting. Each entry of the licences has the full text of its licence, with the names of its authors where the licence asks for that. Something whose licence doesn't go with the app's own can't get into the app.
- **SET-3** What belongs together stands together, in groups of a few settings: calculating, numbers, keys, appearance. Each setting has one row with its name and below it what is chosen now. A switch turns, and everything else opens where it is chosen.
- **SET-4** The settings begin with the tips, a page for what isn't to be seen at once, such as putting a value in between or holding a key. Each tip says in a few words what to do, and where that changes a stack, it shows one before and after. The tips are for the chosen way of calculating. Those that don't fit it are left out. They are only there for those who look for them: nothing pops up.

## 11. The regular way

For those who don't know RPN. In the tables, REGULAR stands for choosing it in the settings, and ENTER for the key that says = then.

- **REG-1** A setting switches from RPN, 2 Enter 3 +, to the regular way, 2 + 3 =. The app starts with RPN. In the regular way signs are written on the line, as between brackets, with × and ÷ before + and −. Enter says = and works the line out. Without a line it does nothing. The result goes on the stack, which is a list of the last results, with everything that can be done with them otherwise. A line with a mistake stays where it is, to be put right. What is on the line when the setting changes is finished in the old way.

| Keys | Stack |
|---|---|
| `REGULAR 2 + 3 ENTER` | `5` |
| `REGULAR 2 + 3 × 4 ENTER` | `14` |
| `REGULAR () 2 + 3 () × 4 ENTER` | `20` |
| `REGULAR 1 ÷ 3 + 1 ÷ 4 ENTER` | `7/12` |
| `REGULAR 0.1 + 0.2 ENTER` | `0.3` |
| `REGULAR 2 xʸ 10 ENTER` | `1024` |
| `REGULAR 5 x² + 1 ENTER` | `26` |
| `REGULAR 12 ÷ 4 1/x ENTER` | `48` |
| `REGULAR 5 ENTER 7 ENTER ENTER` | `5 ; 7` |
| `REGULAR 5 ENTER 2 + ENTER` | `! UNREADABLE ; 5` |
| `REGULAR 5 ÷ 0 ENTER` | `! DIVISION_BY_ZERO` |
| `1 SPACE 2 REGULAR 3 + 4 ENTER` | `1 ; 2 ; 7` |
| `REGULAR 2 + 3 RPN 4 +` | `9` |

- **REG-2** A sign on an empty line goes on with the last result, or with the selected level. +/− begins a negative number there, and so does − if there is no result yet. The results themselves stay as they are.

| Keys | Stack |
|---|---|
| `REGULAR 2 + 3 ENTER × 4 ENTER` | `5 ; 20` |
| `REGULAR 1 ÷ 2 ENTER x² ENTER` | `1/2 ; 1/4` |
| `REGULAR 5 +/− ENTER x² ENTER` | `−5 ; 25` |
| `REGULAR 5 ENTER +/− 3 × 2 ENTER` | `5 ; −6` |
| `REGULAR − 3 + 5 ENTER` | `2` |
| `REGULAR 5 ENTER 7 ENTER TAP:2 + 1 ENTER` | `5 ; 6 ; 7` |
| `REGULAR ×` | `! EMPTY_STACK` |

- **REG-3** While something is on the line, a tap on a level writes its value there, exactly and in brackets where it needs them. The Space key says Ans and does that with the last result. A × comes between two numbers that would run into each other. The space bar of a hardware keyboard does nothing.

| Keys | Stack |
|---|---|
| `REGULAR 7 ENTER 5 ENTER 100 − TAP:2 ENTER` | `7 ; 5 ; 93` |
| `REGULAR 1 + 2 ENTER 10 ÷ SPACE ENTER` | `3 ; 10/3` |
| `REGULAR 1 ÷ 2 ENTER 3 xʸ SPACE ENTER` | `1/2 ; √3` |
| `REGULAR 7 ENTER 2 SPACE ENTER` | `7 ; 14` |

- **REG-4** Roots, sines and their like, logarithms and the powers of e and 10 are written before their value, with the brackets for it. sin° says that degrees are set, and what was written keeps its unit. What can't be written works out the line first and then does its work on the result, as .00 or Solve. A selected level is changed as in RPN.

| Keys | Stack |
|---|---|
| `REGULAR √ 9 + 16 ENTER` | `5` |
| `REGULAR √ 9 () + 16 ENTER` | `19` |
| `REGULAR 8 √ 2 () ENTER` | `8√2` |
| `REGULAR 2 + SIN 30 ENTER` | `5/2` |
| `REGULAR 2 SIN 20 + 10 ENTER` | `1` |
| `REGULAR SIN 20 ENTER` | `0.342020143326` |
| `REGULAR SIN 30 ANGLE_UNIT ENTER` | `1/2` |
| `REGULAR ANGLE_UNIT SIN π ÷ 6 ENTER` | `1/2` |
| `REGULAR ASIN 0.5 ENTER` | `30` |
| `REGULAR ATAN 1 () × 2 ENTER` | `90` |
| `REGULAR LOG 1000 () + LN e ENTER` | `4` |
| `REGULAR 5 TEN_POW 3 ENTER` | `5000` |
| `REGULAR EXP 1 ENTER` | `2.71828182846` |
| `REGULAR LN 1 +/− ENTER` | `! NOT_REAL` |
| `REGULAR 10 ÷ 3 .00` | `3.33` |
| `REGULAR 2 x [=] 7 8 SOLVE` | `x=39` |
| `REGULAR 9 ENTER 5 ENTER TAP:2 √` | `3 ; 5` |

- **REG-5** A percentage after + or − is one of what comes before it, as in a shop. Everywhere else % is a hundredth. That goes for brackets in RPN too.

| Keys | Stack |
|---|---|
| `REGULAR 100 + 19 % ENTER` | `119` |
| `REGULAR 119 − 19 % ENTER` | `96.39` |
| `REGULAR 50 + 50 + 10 % ENTER` | `110` |
| `REGULAR 100 + 19 +/− % ENTER` | `81` |
| `REGULAR 200 × 15 % ENTER` | `30` |
| `REGULAR 100 + 2 × 5 % ENTER` | `100.1` |
| `() 119 − 19 % EVAL` | `96.39` |

- **REG-6** Macros stay RPN, whichever way is set, so that one that was made or received works everywhere. The line is worked out first. The macro editor shows the keys as they are in RPN.
