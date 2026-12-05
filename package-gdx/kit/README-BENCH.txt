MOBA engine trial: benchmark kit
================================

Thank you for running this. It measures how fast a prototype 3D renderer for a
university course project draws on your machine, and writes the numbers to one
text file. Please send that file back.

How to run
----------
  Windows   Unzip the whole folder (right-click the zip, Extract All), then
            double-click bench.bat.
  macOS     Unzip, then double-click bench.command.
  Linux     Unzip, then in a terminal:  ./bench.sh

It takes 2 to 12 minutes. No game window appears. A text window shows progress.
If this is a laptop, plug it in first, and close games and other heavy programs.

When it finishes, send back the file  bench-results.txt  from this folder
(see "Sending the results"). After that you can delete the folder. Nothing is
installed.

Sending the results
-------------------
Either:
  - Open a new issue at
        https://github.com/learn-compsci/moba-bench-kit/issues/new/choose
    and drag bench-results.txt into it. This needs a GitHub account, and the
    issue is PUBLIC: anyone can read the hardware description in the file.
  - Or send the file privately to the person who asked you to run this.

If your computer warns you
--------------------------
The program is not signed, so the system may warn about it. We would like to
know what it showed (a photo or the wording is useful).

  Windows   "Open File - Security Warning" (the publisher could not be
            verified): click Run. This is the usual one.
            "Windows protected your PC": click More info, then Run anyway.
            If there is no Run anyway button, stop there and tell us.
  macOS     "bench.command cannot be opened" or "Apple could not verify":
            open System Settings, Privacy & Security, scroll down, and click
            Open Anyway. Or, in Terminal:
                xattr -dr com.apple.quarantine <path to this folder>
            and double-click bench.command again.

What it collects, and why
-------------------------
Why: the course is choosing a 3D engine and graphics settings for a game that
several hundred students will run on their own computers. We need to know how fast
the prototype draws on the range of machines people actually own.

What goes into bench-results.txt, and nowhere else:
  - Timings: how many milliseconds each test frame took.
  - A description of the hardware: computer model, processor, amount of
    memory, graphics cards and driver versions, operating system version,
    screen size, and whether a laptop was on battery.

What it does not collect:
  - No user name, computer name, or folder names. The kit removes them from
    everything it writes.
  - No serial numbers, network addresses, or accounts.
  - Nothing about your files, programs, or anything you do on the computer.

Nothing is sent anywhere. The kit does not use the network. You decide
whether to send the file, and you can open it first: it is plain text and
short.

How the results are used: the numbers and the hardware description go into
the project's design notes. Your name is not attached, unless you post the
file as a public GitHub issue, where your GitHub account name is visible.

Removing it afterwards
----------------------
Delete this folder and the zip you downloaded. That is everything.
  - Nothing is installed, and no settings are changed.
  - While it runs, the kit keeps its temporary files in a "bench-tmp" folder
    here, and deletes that folder when it finishes.
  - Your graphics driver may keep its own small cache of the compiled test
    scene, as it does for any 3D program.
  - macOS only: bench.command first removes the "downloaded from the
    internet" mark from this folder, so that macOS asks about the script
    once and does not ask again about the app inside.
