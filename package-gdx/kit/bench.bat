@echo off
rem MOBA engine trial benchmark. Double-click to run. Writes bench-results.txt next to this file.
cd /d "%~dp0"
echo MOBA engine trial benchmark
echo.
echo This takes 2 to 12 minutes. No game window appears; progress is printed here.
echo If this is a laptop, plug it in. Close games and other heavy programs.
echo.
echo It records this computer's hardware (model, processor, graphics, OS version, screen)
echo and the timings in bench-results.txt. Nothing is sent anywhere; you choose whether to send the file.
echo.
rem The launcher is a GUI program, so its output only shows when piped.
"%~dp0moba-trial.exe" kit bench-results.txt | findstr "^"
echo.
if exist bench-results.txt (
  echo Please send back the file bench-results.txt in this folder:
  echo   %~dp0bench-results.txt
) else (
  echo The benchmark did not start. Please report that, with any message Windows showed.
)
echo.
pause
