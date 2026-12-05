# MOBA engine trial: benchmark kit

This measures how fast a prototype 3D renderer for a university course project draws on your machine. You run it one of two ways and send back one text file. It takes 2 to 12 minutes, installs nothing, and is removed by deleting one folder.

Thank you for running it. Before you do: [what it collects and why](#what-it-collects-and-why), and [how to remove it](#removing-it-afterwards).

| | Route A: run from source | Route B: download and double-click |
|---|---|---|
| You need | Java 21 or newer, and git | Nothing |
| Security warnings | None expected | Likely: the download is not signed |
| Works on | Windows, macOS, Linux | Windows, Apple Silicon Macs, Linux |

## Route A: run from source

You need a JDK, version 21 or newer (`java -version` shows it; [Temurin](https://adoptium.net/) is a free one), and git. If this is a laptop, plug it in first, and close games and other heavy programs.

```
git clone https://github.com/learn-compsci/moba-bench-kit
cd moba-bench-kit
./run-bench.sh
```

On Windows the last line is `run-bench.bat` in Command Prompt, or `.\run-bench.bat` in PowerShell.

The first run downloads Gradle and the libraries (about 200 MB) into the `moba-bench-kit` folder, then compiles. No game window appears; the terminal shows progress. The results are in `bench-results.txt` in the `moba-bench-kit` folder. Go to [Send the results](#send-the-results).

## Route B: download and double-click

### 1. Download

| Your computer | Download |
|---|---|
| Windows (64-bit) | [moba-bench-winx64.zip](https://github.com/learn-compsci/moba-bench-kit/releases/latest/download/moba-bench-winx64.zip) |
| Mac with Apple Silicon (M1 or later) | [moba-bench-macm1.zip](https://github.com/learn-compsci/moba-bench-kit/releases/latest/download/moba-bench-macm1.zip) |
| Linux (x86-64) | [moba-bench-linuxx64.zip](https://github.com/learn-compsci/moba-bench-kit/releases/latest/download/moba-bench-linuxx64.zip) |

Intel Macs are not supported.

### 2. Run

If this is a laptop, plug it in first, and close games and other heavy programs.

- **Windows:** unzip the whole folder (right-click the zip, **Extract All**), then double-click `bench.bat`.
- **macOS:** unzip, then double-click `bench.command`.
- **Linux:** unzip, then run `./bench.sh` in a terminal.

No game window appears. A text window shows progress and says when it has finished.

### 3. If your computer warns you

The program is not signed, so the system may warn about it. Please tell us what it showed; a photo or the wording is useful.

- **Windows, "Open File - Security Warning"** (the publisher could not be verified): click **Run**. This is the usual one.
- **Windows, "Windows protected your PC":** click **More info**, then **Run anyway**. If there is no **Run anyway** button, stop there and tell us.
- **macOS, "bench.command cannot be opened" or "Apple could not verify":** open **System Settings → Privacy & Security**, scroll down, and click **Open Anyway**. Or run this in Terminal, then double-click `bench.command` again:

  ```
  xattr -dr com.apple.quarantine <path to the unzipped folder>
  ```

## Send the results

The kit writes one file, `bench-results.txt` (route A: in the `moba-bench-kit` folder; route B: in the unzipped folder). Send it back one of two ways:

- [Open a new issue](https://github.com/learn-compsci/moba-bench-kit/issues/new/choose) and drag the file into it. **Issues here are public:** anyone can read the hardware description in the file.
- Or send the file privately to the person who asked you to run this.

It is just as useful to hear that the kit did **not** work: what you clicked, and what the computer said.

Afterwards you can delete the folder.

## What it collects, and why

**Why.** The course is choosing a 3D engine and graphics settings for a game that several hundred students will run on their own computers. We need to know how fast the prototype draws on the range of machines people actually own.

**What goes into `bench-results.txt`, and nowhere else:**

- Timings: how many milliseconds each test frame took.
- A description of the hardware: computer model, processor, amount of memory, graphics cards and driver versions, operating system version, screen size, and whether a laptop was on battery.

**What it does not collect:**

- No user name, computer name, or folder names. The kit removes them from everything it writes.
- No serial numbers, network addresses, or accounts.
- Nothing about your files, programs, or anything you do on the computer.

**Nothing is sent anywhere.** The benchmark does not use the network. (Route A's build downloads Gradle and the libraries; it uploads nothing.) You decide whether to send the file, and you can open it first: it is plain text and short.

**How the results are used.** The numbers and the hardware description go into the project's design notes. Your name is not attached, unless you post the file as a public issue here, where your GitHub account name is visible.

## Removing it afterwards

Nothing is installed and no settings are changed.

- **Route A:** delete the `moba-bench-kit` folder. Gradle, the libraries and the build output are all inside it, and no background process is left running. (The JDK and git are yours; the kit did not install them.)
- **Route B:** delete the unzipped folder and the zip you downloaded.

While it runs, the kit keeps its temporary files in a `bench-tmp` folder beside the results file, and deletes that folder when it finishes. Your graphics driver may keep its own small cache of the compiled test scene, as it does for any 3D program.

Route B on macOS only: `bench.command` first removes the "downloaded from the internet" mark from the unzipped folder, so that macOS asks about the script once and does not ask again about the app inside.

## Licence

The code in this repository is under the [MIT licence](LICENSE). It is a throwaway prototype, published so that the benchmark can be built and inspected; it is not maintained as a library.

Third-party parts keep their own licences:

- The 3D models baked into `assets/baked/` are from [Kenney](https://kenney.nl/)'s asset packs, released under CC0.
- [libGDX](https://libgdx.com/) (Apache 2.0) and [LWJGL](https://www.lwjgl.org/) (BSD 3-clause) are downloaded by the build and included in the route B zips.
- The route B zips bundle an [Eclipse Temurin](https://adoptium.net/) Java runtime (GPL v2 with the Classpath Exception); its licence files are in the zip's `runtime/legal` folder.
