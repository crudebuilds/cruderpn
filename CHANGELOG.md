# Changelog

## 0.8

- The app is called CrudeRPN now, and has a new icon. Up to here it was Stylo RPN
- To Android it is another app, which starts empty beside the old one. To take the stack along, share it as text from the old app and pick CrudeRPN
- The settings lead to the source code, the privacy policy and the licences of everything the app is built from
- sin, cos, tan and their inverses, ln, eˣ, log, 10ˣ and the constant e. 30 sin is ½ and 45 sin is √2/2; ½.5 shows where a decimal came from. DEG switches to radians
- The functions are in three groups with tabs: sin and ln, algebra, percent and numbers
- A tap on a level selects it, without a menu. Keys then work there as if it were level 1: with 1, 3 and 5 on the stack and 3 selected, ⌫ leaves 1 and 5, and + leaves 4 and 5
- To put a value in between, type it and tap the level it should follow
- While a level is selected, there is a button to copy it. A tap on the number of a level doesn't add anything up any more; holding + does, from the selected level up
- While a level is being edited, a tap beside the field gives up the change
- C, M and L take the place of A, B and C: a tap uses the last constant, macro or function again, and holding opens the list. A, B and C are in the list of C, with π and e
- The macros moved into the list of M, so the function keys have their space
- No handwriting any more: it didn't work well enough. The pen still moves levels, crosses them out and erases them
- In the lists of C, M and L, what was used last is on top. Σ and Π are not in the list of L, because holding + and × has them at hand
- Giving a macro a name no longer ends the app on phones where the keyboard leaves little room
- If the app should ever fail, it says so and shows a report, which you can copy or send by e-mail. Your stack stays, and nothing is sent by itself
- The app needs less than half the memory for algebra. Only the first integral after a start takes a moment longer
- A filter over all functions: tap the magnifier and type, for example, asin
- Holding 3 gives π
- Between brackets, A, B or C can stand right before another letter: with 5 kept as A, Ax is 5x
- sin, cos and tan of something like sin(10°) take that as degrees too, as they do with its decimal
- An odd root of a negative number is negative: the third root of -8 is -2
- Large powers and long formulas that ended in “Can’t read that formula” work, such as (x+1)^400 expanded
- Min, Max and Abs keep a root as a root
- Solve says so if an equation is true for every value
- A value that would get too large to draw or save is refused with a message, and the stack stays as it was
- With a screen reader, each level is one item, with its number, its value and what can be done with it
- Keys keep a size that is easy to hit in a small window, such as half of a split screen, and scroll there

## 0.7

- Tap a level for its menu: Edit, Copy, Duplicate, Move to level 1, Add up to here, Remove. The small buttons to hit while dragging are gone
- Edit any level where it is: a double-tap makes it a small field. Enter keeps the change, Clear leaves the old value
- Dragging a level rearranges the stack, wherever it is dropped. To combine two, rest on one for half a second, let go, and pick 3 + 4, 3 − 4 and so on from the menu
- Drag what you have typed from the line into any gap of the stack
- A bin as wide as the tools appears while you drag
- While you drag, the line says what letting go will do: "to level 2", or "3 & 4: combine"
- Tap the number of a level to add up everything from there down. Hold it to see the sum first
- A pen only presses the keys and no longer writes across them. To write, open the paper with the pen button
- Keys vibrate at the moment they are touched, no longer when they are let go. The setting says so if the phone itself blocks vibration
- An empty stack is just empty, without a text in its place or a message

## 0.6

- Share the stack as a worksheet: as a picture with fractions and roots as in print, the date and a title of your own, or as text
- Go on with shared text: pick Stylo RPN when you share it from a chat, a note or a mail, and the values are on the stack again
- Decimals without an end keep 15 digits when they are edited or shared as text, instead of 12
- A slim bar shows where there is more to scroll: beside the stack, a long macro and the settings, and below many macros
- The key for a new macro stays in sight, however many there are

## 0.5.1

- The macro editor begins with the digits and signs, so that Enter, Enter, + is right at hand
- The key f(x) says 123 while the functions are in front, because that is where it leads
- A hardware keyboard works in the macro editor
- A smaller download

## 0.5

- Hold + to add up the whole stack, or × to multiply it: the result shows while you hold, letting go takes it, moving away doesn't. Σ and Π are also keys of their own
- Macros: write down keys such as Dup, Dup, Σ and run them with one tap. The editor shows what they would do to the stack
- The key = is now called Eval, which is what it does
- Negative numbers on the stack are slightly red. It can be switched off in the settings

## 0.4

- Clear key on both layouts and on the row below the paper: it empties the line, or the stack if the line is empty. Undo brings everything back
- Work goes on exactly where it stopped: undo and redo steps, the cursor, a level being edited and the open paper are now kept too, even if the phone goes out
- White space and new lines separate numbers in pasted text
- A mistake in the app no longer costs any value
- Needs Android 10 or later
- 10ⁿ moved to the function keys. It can be put back with "Arrange the keys"

## 0.3.2

- Classic RPN is the layout at first
- Space key, to put several numbers on one line: 1 Space 3 +

## 0.3

- Modern interface with fractions and roots as they are written
- Drag and drop everywhere, with a finger, a pen, and between apps
- The pen works on the stack: move, combine, cross out
- Algebra by Symja, settings, dark mode, and keys that can be arranged

## 0.2

- First version with keys, handwriting and exact fractions
