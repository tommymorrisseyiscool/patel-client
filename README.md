# Patel Client

A lightweight, **legal / no-advantage** client-side Fabric mod for Minecraft 1.21.11 (Java 21).

## Features
- **Payment alerts** - reads chat and detects when ANY player pays you.
  - **$10M+**: black, slightly transparent rounded popup (top-left), big solid-green amount, enchanting table sound.
  - **$100M+**: special popup (gold border, "HUGE PAYMENT"), ender dragon roar + fireworks, cut off at 4 seconds.
  - Both thresholds are adjustable in the menu.
- **Left Alt menu** - modern rounded UI. Toggle overlays and drag them anywhere. Saved to `config/patelclient.json`.
- **Overlays**: FPS, Ping, CPS, Speed, Coordinates, Direction, Clock, Memory, World Day, Armor Status, Keystrokes, Potion Effects.

Deliberately NOT included: x-ray, fullbright, reach/hitbox display, auto-clicker, killaura, or anything else that gives a gameplay advantage. Still check your server's rules before using any client mod.

## Getting the jar (no installs needed)
GitHub builds it for you:

1. Open the **Actions** tab of this repo.
2. Click the newest **Build Patel Client** run (green check = success).
3. Scroll to **Artifacts** and download **Patel-Client-jar** (a zip containing `patel-client-1.0.0.jar`).
4. Unzip it, and put the jar in `.minecraft/mods` together with **Fabric API for 1.21.11** (from Modrinth).
5. Install Fabric Loader for 1.21.11 (fabricmc.net/use) and launch the Fabric profile.

Every push to the repo rebuilds automatically. You can also press **Run workflow** on the Actions page.

## If the build fails (red X)
Open the failed run, open the **Build jar** step and read the error.
- *"Could not find ... yarn / fabric-api / loader"* -> update the version in `gradle.properties` using https://fabricmc.net/develop
- *Java "cannot find symbol" / "method does not exist"* -> a Minecraft method name differs; copy the error to get it fixed.

## Getting payment detection to match your server
Turn on **Chat debug** in the menu, get paid, and read the `[Patel Client debug]` line. If no popup appeared, edit the patterns in `Notifier.java`, or set `customPattern` in `config/patelclient.json` with named groups `name`, `amount`, `suffix`:
```
"customPattern": "^(?<name>\\w+) sent you \\$(?<amount>[\\d,.]+)(?<suffix>[KMBkmb]?)"
```
Use **Test normal / Test special** in the menu to check visuals and sounds.
