#!/bin/bash
# Shares and opens again, over and over, and shows what Android says about it when the app doesn't appear.
T=io.github.crudebuilds.cruderpn.smoke.SmokeTest
adb root; sleep 3; adb wait-for-device
adb install -r app/build/outputs/apk/preview/app-preview.apk; adb install -r $(find smoke/build/outputs -name '*.apk' | head -1)
I=$(adb shell pm list instrumentation | grep cruderpn | head -1 | sed 's/instrumentation:\([^ ]*\).*/\1/' | tr -d '\r'); echo "with $I"
adb logcat -G 16M
bad=0
for n in $(seq 20); do
  adb logcat -c; s=$(date +%s)
  out=$(adb shell am instrument -w -e class "$T#workGoesOnFromWhatWasShared" "$I")
  if echo "$out" | grep -q "^OK"; then echo "ROUND $n ok $(($(date +%s) - s)) s"; else
    bad=$((bad + 1)); echo "ROUND $n FAILED"; echo "$out" | grep -E "Error|isn't|There is|SmokeTest.kt" | head -8
    adb logcat -d | grep -vE "chatty|GoogleApi|Finsky|UiDevice|TestRunner|ViewRootImpl|HWUI|libEGL|nativeloader|ApplicationLoaders|GraphicsEnv" | grep -E "ActivityTaskManager|ActivityManager|WindowManager|cruderpn|Background activity|BAL|ANR|lowmemory|lmkd|Input channel|InputDispatcher" | cut -c1-330 | tail -170; fi
  [ $bad -ge 2 ] && break
done
echo "RESULT phone $1: $bad failed of $n"
