# MOBA engine trial: benchmark kit

This measures how fast a prototype 3D renderer for a university course project draws on your machine. You download a zip, double-click one file, and send back one text file. It takes 2 to 10 minutes and installs nothing.

Thank you for running it.

## 1. Download

| Your computer | Download |
|---|---|
| Windows (64-bit) | [moba-bench-winx64.zip](https://github.com/learn-compsci/moba-bench-kit/releases/latest/download/moba-bench-winx64.zip) |
| Mac with Apple Silicon (M1 or later) | [moba-bench-macm1.zip](https://github.com/learn-compsci/moba-bench-kit/releases/latest/download/moba-bench-macm1.zip) |
| Linux (x86-64) | [moba-bench-linuxx64.zip](https://github.com/learn-compsci/moba-bench-kit/releases/latest/download/moba-bench-linuxx64.zip) |

Intel Macs are not supported.

## 2. Run

If this is a laptop, plug it in first, and close games and other heavy programs.

- **Windows:** unzip the whole folder (right-click the zip, **Extract All**), then double-click `bench.bat`.
- **macOS:** unzip, then double-click `bench.command`.
- **Linux:** unzip, then run `./bench.sh` in a terminal.

No game window appears. A text window shows progress and says when it has finished.

## 3. If your computer warns you

The program is not signed, so the system may warn about it. Please tell us what it showed; a photo or the wording is useful.

- **Windows, "Windows protected your PC":** click **More info**, then **Run anyway**. If there is no **Run anyway** button, stop there and tell us.
- **macOS, "bench.command cannot be opened" or "Apple could not verify":** open **System Settings → Privacy & Security**, scroll down, and click **Open Anyway**. Or run this in Terminal, then double-click `bench.command` again:

  ```
  xattr -dr com.apple.quarantine <path to the unzipped folder>
  ```

## 4. Send the results

The kit writes one file, `bench-results.txt`, in the unzipped folder. Send it back one of two ways:

- [Open a new issue](https://github.com/learn-compsci/moba-bench-kit/issues/new/choose) and drag the file into it. **Issues here are public:** anyone can read the hardware description in the file.
- Or send the file privately to the person who asked you to run this.

It is just as useful to hear that the kit did **not** work: what you clicked, and what the computer said.

Afterwards you can delete the folder.

## What it does

- Draws a test scene off-screen 3 or 6 times and times each frame.
- Reads the machine's hardware description: computer model, processor, memory, graphics card and driver, operating system version, screen size, and whether a laptop is on battery.
- Writes all of that to `bench-results.txt`. That file is the only output. You can open it and check before sending it.
- It does not use the network. It does not read your files. It does not record your user name, the computer's name, or any folder names.
- On macOS, `bench.command` first removes the "downloaded from the internet" mark from the unzipped folder only, so that macOS asks about the script once and does not ask again about the app inside.
- It leaves about 2 MB of unpacked program libraries in the system temp folder.

The kit uses [libGDX](https://libgdx.com/), [LWJGL](https://www.lwjgl.org/), a bundled [Eclipse Temurin](https://adoptium.net/) Java runtime, and 3D models by [Kenney](https://kenney.nl/) (CC0).
