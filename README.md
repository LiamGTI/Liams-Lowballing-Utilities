# Liam's Lowballing Utilities (LLU)

![Minecraft 26.2](https://img.shields.io/badge/Minecraft-26.2-55a630)
![Fabric](https://img.shields.io/badge/Loader-Fabric-d4c5a1)
![Java 25](https://img.shields.io/badge/Java-25-orange)
![Version 0.1.0](https://img.shields.io/badge/Version-0.1.0-blue)

**A client-side Hypixel SkyBlock mod built specifically for lowballers.**

Get notified when buyers visit, compare items against auctions, and spot changed items in repeat trades.

[Download / Releases](https://github.com/LiamGTI/Liams-Lowballing-Utilities/releases) · [Full guide](docs/GUIDE.md) · [Discord](https://discord.gg/feuufAsztR)

**Public alpha.** Bugs are possible. Trade checks cover selected items and cannot guarantee a scam-free trade. Always inspect the final offer before accepting.

## Features

**Visitor alerts** — Customizable on-screen alerts and sounds, including grouped arrivals.

![Visitor alert](docs/screenshots/visitor-alert.png)

**Pinned items** — Keep a seller's /show tooltip visible while comparing Auction House listings.

![Auction comparison](docs/screenshots/auction-comparison.png)

**Trade checks** — Check items in the trade window and flag changes or missing items during the first offer and in later trades.

![Trade comparison warning](docs/screenshots/trade-warning.png)

**Recent visitors** — View your last 10 unique visitors with customizable clickable commands. Configure all four utilities through `/llu`.

[More screenshots](docs/screenshots/) · [Settings and detailed instructions](docs/GUIDE.md)

## Installation

1. Install Minecraft **26.2**, [Fabric Loader](https://fabricmc.net/use/installer/) **0.20.1+**, and Java **25** or newer.
2. Install Fabric API **0.161.0 or newer for Minecraft 26.2**. [Compatible Fabric API download](https://modrinth.com/mod/fabric-api/version/cSTVVyPF)
3. Download LLU from [Releases](https://github.com/LiamGTI/Liams-Lowballing-Utilities/releases) when available, or [build from source](docs/GUIDE.md#build-from-source).
4. Place both mod JARs in the profile's `mods` folder. Remove any older LLU or VisitorPing JAR.
5. Launch Minecraft and type `/llu` to get started.

## Commands

| Command | Action |
| --- | --- |
| `/llu` | Settings and in-game guide |
| `/llu test` | Preview visitor alert |
| `/llu recent` | Recent visitors |
| `/llu unpin` | Clear pinned item |

[All commands and advanced settings](docs/GUIDE.md#commands)

## Credits and licensing

LLU is distributed under the [MIT License](LICENSE). Copyright (c) 2026 Liam Mullaney.

The head-skin index is derived from the MIT-licensed [NEU item repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO). Its [original license](src/main/resources/assets/visitorping/NEU-LICENSE.txt) is included in the source and release JAR.

LLU is an independent project. Use client-side mods at your own risk and follow Hypixel's rules.
