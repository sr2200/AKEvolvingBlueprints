@echo off
rem AK Evolving Blueprints: screenshots for the download page (Docs\release\post-draft.md).
rem   Opens a game window for a few minutes (do not touch it while it runs): a new world, 1920x1080, in Japanese.
rem   PostScreenshots (src\gametest) decides what to take. The images go to Docs\release\Screenshot\auto.
rem   release.bat runs this after the build. The version is not raised. Other arguments go to Gradle (e.g. shots.bat --offline).
setlocal
cd /d "%~dp0"

rem Full path: some environments do not run programs from the current folder (NoDefaultCurrentDirectoryInExePath).
call "%~dp0gradlew.bat" runClientGameTestShots %1 %2 %3 %4
if errorlevel 1 (
  echo Some screenshots could not be taken. See the log above.
  exit /b 1
)
echo Screenshots: %~dp0..\..\Docs\release\Screenshot\auto
endlocal
