# Architecture

How CrudeRPN is built, and why. What it does is in [SPEC.md](../SPEC.md).

## The parts

| Module | What it is | Tests |
|---|---|---|
| `core` | The calculator in plain Kotlin. It knows nothing of Android | Fast unit tests, and the tables in SPEC.md |
| `app` | The state, the pen and the screens | Unit tests, and interface tests on a simulated phone |
| `smoke` | Uses the finished, minified app from outside | On an emulator or a phone |

Packages only know those further down this list. `ArchitectureTest` fails otherwise.

| Package | Knows | Holds |
|---|---|---|
| `io.github.crudebuilds.cruderpn` | everything | `MainActivity`, `CrudeRpnApp`, the hardware keyboard, the crash report |
| `….ui` | `state`, `pen`, `core` | Everything that is drawn. The only place with words, colours and icons |
| `….pen` | `core` | What a pen does that a finger doesn't: crossing out, picking up at once, and keeping the hand away |
| `….state` | `core` | `AppState`, `CalcModel`, saving. No Compose |
| `….core` | `core.maths` | `Calculator`, `Session`, `Key`: the stack, the line, undo. `Worksheet`: the steps, and the text that is shared |
| `….core.maths` | nothing | Numbers, expressions, parsing, writing, Symja |

## State

There is one state, and one place where it changes. It follows Android's guide to app architecture: state flows down, events flow up.

```
          Action                       Step
 screens ────────► CalcModel.on ────────────► Calculator (core, pure functions)
    ▲                  │  ▲                        │
    │     AppState     │  └────────────────────────┘
    └──────────────────┤          new Session
                       ├────────► Storage          one JSON file, after every change
                       └────────► SavedStateHandle page and function board
```

- **`AppState`** is immutable and holds everything the screen shows. Screens get it as a parameter and send an `Action`. They never see the model; `ArchitectureTest` checks that too.
- **`CalcModel`** is the ViewModel. It survives a turn of the phone. `on(action)` has a branch for every action, so a new one that isn't handled doesn't compile.
- **`Calculator`** turns a `Session` into a new one and changes nothing. A key that can't work gives the same session back with an error, so no value can get lost halfway.
- **`StepRunner`** carries steps out in order. Most are done at once on the main thread. If one needs Symja, it and all that follow wait their turn in the background.
  `preview` works a step out without carrying it out, for what a held key would do and for the macro editor.
- **`Storage`** writes the whole of `Saved` with Jetpack DataStore, which replaces the file in one go. The state is never half written.
  What goes in has to come out again: `Expr.fits` keeps values from getting so deep that the JSON library gives up on the whole file.

What lives where:

| State | Where | How long |
|---|---|---|
| Stack, the steps that led to it, line, cursor, memories, undo steps, settings, macros, what was used last | `Saved`, in the file | Until the app is removed |
| Page, function board, whether the filter is open, which macro is being edited | `SavedStateHandle` | Until the person closes the app |
| Message, open list, picked key, held key, preview, "working" | `AppState` only | While the app runs |
| What is being dragged or crossed out, the text of the filter, scroll positions | Next to where it is used | While it happens |

### Changing what is saved

People update, and their stack and their macros have to survive that.

- A new part needs a default. A name that was ever saved stays, or gets `@SerialName` with the old one.
- `SavingTest` in `core` holds an example of the stack in the file, and `StorageTest` in `app` the file of 0.8-rc1. If one fails, old files no longer read the same: add a way to read them before you change the example.
- Keys are saved by name, in macros and layouts. One that isn't wanted any more stays in `Key`, or the macros with it are gone. `Key.isRetired` keeps it from being offered. The number of places on a board must not change.
- The parts are read one by one, so a damaged one doesn't cost the others.

## Which phones

`minSdk` is 29, Android 10. In October 2026 that covered about 94 % of phones in Google's numbers, against 88 % for Android 11 and 78 % for Android 12.
Android 10 is also where some pen phones stopped. Supporting it costs three small version checks: the phone's own colours, the night mode at the start, and the
"copied" message. Raise it when a check becomes a real burden, not for tidiness.

`targetSdk` is always the newest. It says which version the app was tested for and excludes nobody.

The interface tests run on both ends, `NEWEST` and `OLDEST` in `UiTest`, and so does the smoke test in CI.

## Decisions

- **Own number type instead of a library.** Exact fractions are the heart of the app: `Rational` is two `BigInteger`s and little else.
- **Symja only where it is needed.** Everyday arithmetic works without it, at once. It sits behind the interface `Algebra`, on a thread of its own with a large stack and a time limit. That thread is the only one: Symja starts none itself, so a fault in it becomes a message.
- **Symja isn't trusted.** It is large and has faults: some roots with the wrong sign, some integrals without a part, some solutions that solve nothing. `Check` works out question and answer with plain numbers and compares them. `RandomTest` does the same with every step on a worksheet, so that both parts check each other.
- **The steps of the worksheet are found by their values.** A `Calculation` holds what was worked out and what came of it. Which of them led to the stack is asked when it matters: those whose result is on it, and those whose result went into one of these. So a value needs no tag that every move, copy and save would have to carry along. The price is that a number typed again counts as the calculated one.
- **What is shared as text is what can be read.** Nothing hidden is in it. `RandomTest` sends worksheets there and back.
- **No dependency injection framework.** `CrudeRpnApp` makes two objects, and `MainActivity` hands them to the model. Constructors do the rest.
- **No handwriting.** What can read it on the phone, without the internet, doesn't do so well enough.
- **Own crash report.** The libraries for it are made to send reports, which this app must not do. `CrashReport` writes a file, and `ReportActivity` shows it in a process of its own.
- **Own drag source.** Compose's can't be combined with a tap or picked up by a pen at once. The rest of drag and drop is Android's own, so it works between apps.
- **The formatter decides about style**, and warnings are errors, in Kotlin and in lint. Neither is up for discussion in a review.
