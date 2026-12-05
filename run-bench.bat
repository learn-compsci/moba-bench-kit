@echo off
rem Route A: build and run the benchmark from source. Needs Java 21 or newer. Writes bench-results.txt in this folder.
cd /d "%~dp0"
echo MOBA engine trial benchmark (from source)
echo.
echo The first run downloads Gradle and the libraries (about 200 MB) into this folder and compiles;
echo that can take a few minutes. The benchmark itself takes 2 to 12 minutes. No game window appears.
echo If this is a laptop, plug it in. Close games and other heavy programs.
echo.
echo It records this computer's hardware (model, processor, graphics, OS version, screen)
echo and the timings in bench-results.txt. Nothing is sent anywhere; you choose whether to send the file.
echo.
rem Everything Gradle downloads stays in this folder, and no background Gradle process is left running,
rem so deleting the folder afterwards removes it all.
set "GRADLE_USER_HOME=%~dp0.gradle-home"
call "%~dp0gradlew.bat" --no-daemon -q bench
echo.
if exist bench-results.txt (
  echo Please send back the file bench-results.txt in this folder:
  echo   %~dp0bench-results.txt
) else (
  echo The benchmark did not run. Please report that, with the messages above.
)
