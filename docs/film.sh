#!/bin/sh
# Makes the film in the README from the app itself, as FilmTest.kt plays it. Needs ffmpeg.
set -e
cd "$(dirname "$0")/.."
rm -rf app/build/film
./gradlew :app:testDebugUnitTest --rerun --tests '*FilmTest' -Pfilm
ffmpeg -v error -y -framerate 25 -i app/build/film/%05d.png \
    -vf "scale=640:-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=128[colours];[b][colours]paletteuse=dither=none:diff_mode=rectangle" \
    docs/film.gif
