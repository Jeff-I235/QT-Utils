@echo off
setlocal
cd /d "%~dp0"
set "MODS=%APPDATA%\ModrinthApp\profiles\SB 1.21\mods"

if not exist "%MODS%\" (
    echo Mods folder not found: "%MODS%"
    goto :fail
)

echo Clearing the build folder...
if exist build rmdir /s /q build
if exist build (
    echo Could not clear the build folder. Close anything using it and try again.
    goto :fail
)

call .\gradlew.bat build
if errorlevel 1 (
    echo Build failed. The mods folder was not changed.
    goto :fail
)

set "JAR="
for %%F in (build\libs\qtutils-*.jar) do (
    echo %%~nxF| findstr /e /c:"-sources.jar" >nul || set "JAR=%%F"
)
if not defined JAR (
    echo No built jar found in build\libs.
    goto :fail
)

echo Removing the old QTUtils...
if exist "%MODS%\qtutils-*.jar*" del /f /q "%MODS%\qtutils-*.jar*"
if exist "%MODS%\qtutils-*.jar*" (
    echo Could not remove the old jar. Close Minecraft and try again.
    goto :fail
)

move /y "%JAR%" "%MODS%\" >nul
if errorlevel 1 (
    echo Could not move the new jar.
    goto :fail
)

for %%F in ("%JAR%") do echo Installed %%~nxF
exit /b 0

:fail
exit /b 1
