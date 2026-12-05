#!/bin/sh
# MOBA engine trial benchmark (Linux). Run from a terminal: ./bench.sh   Writes bench-results.txt next to this file.
cd "$(dirname "$0")" || exit 1
echo "MOBA engine trial benchmark"
echo
echo "This takes 2 to 12 minutes. No game window appears; progress is printed here."
echo "If this is a laptop, plug it in. Close games and other heavy programs."
echo
echo "It records this computer's hardware (model, processor, graphics, OS version, screen)"
echo "and the timings in bench-results.txt. Nothing is sent anywhere; you choose whether to send the file."
echo
./moba-trial kit "$PWD/bench-results.txt"
echo
if [ -f bench-results.txt ]; then echo "Please send back: $PWD/bench-results.txt"
else echo "The benchmark did not start. Please report that, with any message shown above."; fi
