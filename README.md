# Black Hole Pay (Fabric, Minecraft 1.21.11)

Client-side mod. When Donut SMP tells you "<name> paid you $10 or more", a black hole animation
(swirling stars, glowing accretion disk, collapse, flash, shockwaves, gold "+$1") plays on
your screen with sound. Nothing is sent to the server.

## Get the jar (no programming, about 5 minutes)

1. Make a free account at github.com and click **New repository** (any name, Private is fine).
2. Click **uploading an existing file**, unzip this project, and drag EVERYTHING inside the
   folder into the page (including the `.github` folder). Click **Commit changes**.
   - If `.github/workflows/build.yml` didn't upload: **Add file > Create new file**, type
     `.github/workflows/build.yml` as the name, paste in the contents of that file, commit.
3. Open the **Actions** tab. The "Build mod jar" run starts by itself (click the green button
   to enable Actions if it asks). Wait 3-5 minutes for the green check.
4. Click the finished run, scroll to **Artifacts**, download **BlackHolePay-jar**, unzip it.
   The `.jar` inside is your mod.

## Install

- Fabric Loader 0.18+ for Minecraft **1.21.11** (fabricmc.net/use)
- **Fabric API 0.141.1+1.21.11** (Modrinth) in your mods folder
- `blackhole-pay-1.0.0.jar` in `.minecraft/mods`

## Use

- `/blackhole` plays the animation instantly so you can test it.
- `/blackhole debug` echoes any chat line containing "paid" so you can see the exact format.
- `/blackhole settings` opens the in-game settings menu.
- Default animation minimum: `$10`.
- Default corner notification minimum: `$2`.
- Both thresholds can be changed in `/blackhole settings` and are saved to `.minecraft/config/blackholepay.properties`.
- `volume=1.0` controls sound volume.

## Build locally instead

Install JDK 21 and Gradle 9.2.1, then run `gradle build` in this folder. Jar: `build/libs/`.
If Gradle says a version doesn't exist, update `gradle.properties` from fabricmc.net/develop.
