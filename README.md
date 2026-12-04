# Puff Launcher (Java desktop app)

Profile manager, Modrinth mod browser and performance mod installer for Fabric 1.21.11.
Profiles are stored in `~/PuffLauncher/`. Each profile has its own `mods` folder.

Not built yet: launching Minecraft from the app. The Play button explains how to launch manually.

## Run from source
    ./gradlew run

## Build the Windows installer (.exe) on Windows
1. Install JDK 21 and WiX Toolset 3.x (`jpackage` needs it for .exe output).
2. Run: `gradlew stageInput`
3. Run:
       jpackage --type exe --name PuffLauncher --app-version 1.0.0 ^
         --input build\jpackage-input --main-jar puff-launcher-1.0.0.jar ^
         --main-class com.example.puff.launcher.PuffLauncher ^
         --dest dist --win-shortcut --win-menu
4. The installer is `dist\PuffLauncher-1.0.0.exe`.

Set your contact in `ModrinthClient.USER_AGENT` before you publish.
