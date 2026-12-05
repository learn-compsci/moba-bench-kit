#!/bin/sh
# Route A: build and run the benchmark from source. Needs Java 21 or newer. Writes bench-results.txt in this folder.
cd "$(dirname "$0")" || exit 1
echo "MOBA engine trial benchmark (from source)"
echo
echo "The first run downloads Gradle and the libraries (about 200 MB) into this folder and compiles;"
echo "that can take a few minutes. The benchmark itself takes 2 to 12 minutes. No game window appears."
echo "If this is a laptop, plug it in. Close games and other heavy programs."
echo
echo "It records this computer's hardware (model, processor, graphics, OS version, screen)"
echo "and the timings in bench-results.txt. Nothing is sent anywhere; you choose whether to send the file."
echo
# Everything Gradle downloads stays in this folder, and no background Gradle process is left running,
# so deleting the folder afterwards removes it all.
GRADLE_USER_HOME="$PWD/.gradle-home" ./gradlew --no-daemon -q bench
echo
if [ -f bench-results.txt ]; then echo "Please send back: $PWD/bench-results.txt"
else echo "The benchmark did not run. Please report that, with the messages above."; fi
