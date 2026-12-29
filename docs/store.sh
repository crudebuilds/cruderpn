#!/bin/sh
# Makes the pictures for Google Play from the app itself, as StoreTest.kt sets them up, and puts them beside the texts in fastlane/.
set -e
cd "$(dirname "$0")/.."
rm -f app/build/screens/store-*.png
./gradlew :app:testDebugUnitTest --rerun --tests '*StoreTest'
to=fastlane/metadata/android/en-US/images
mkdir -p $to/phoneScreenshots
rm -f $to/phoneScreenshots/*.png
cp app/build/screens/store-icon.png $to/icon.png
cp app/build/screens/store-banner.png $to/featureGraphic.png
for picture in app/build/screens/store-[0-9].png; do
    cp "$picture" "$to/phoneScreenshots/${picture##*store-}"
done
