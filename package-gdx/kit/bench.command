#!/bin/sh
# MOBA engine trial benchmark (macOS). Double-click to run. Writes bench-results.txt next to this file.
cd "$(dirname "$0")" || exit 1
echo "MOBA engine trial benchmark"
echo
echo "This takes 2 to 10 minutes. No game window appears; progress is printed here."
echo "If this is a laptop, plug it in. Close games and other heavy programs."
echo
echo "It records this computer's hardware (model, processor, graphics, OS version, screen)"
echo "and the timings in bench-results.txt. Nothing is sent anywhere; you choose whether to send the file."
echo
# The app is not signed. Take the "downloaded from the internet" mark off this folder only, so macOS does not ask
# a second time for the app after it has already asked for this script.
xattr -dr com.apple.quarantine . 2>/dev/null
"MOBA Trial.app/Contents/MacOS/moba-trial" kit "$PWD/bench-results.txt"
status=$?
echo
if [ -f bench-results.txt ]; then echo "Please send back: $PWD/bench-results.txt"
else echo "The benchmark did not start (exit $status). Please report that, with any message shown above or by macOS."; fi
echo
echo "You can close this window."
