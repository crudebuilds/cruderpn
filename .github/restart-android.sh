#!/bin/sh
# Starts Android on the emulator once more, but not its kernel, so that it reads its settings again.
set -e
# Just after the start the connection can still drop.
until adb root; do sleep 2; done
adb wait-for-device
adb shell 'stop && setprop sys.boot_completed 0 && start'
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 1; done
# Away with the lock screen.
adb shell input keyevent 82
