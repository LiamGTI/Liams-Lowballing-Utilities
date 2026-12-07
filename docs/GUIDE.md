# LLU user guide

[Back to README](../README.md)

**Public alpha.** Bugs are possible. Always inspect the final offer before accepting a trade.

## Quick start

1. Run `/llu` to open the settings and in-game guide.
2. Run `/llu test` to preview your visitor alert.
3. Hover over a seller's `/show` link to pin their item, then open the Auction House to compare.
4. Bind the trade-check shortcuts if you want to adjust which items auto-check selects or select items manually.

## Installation

1. Install [Fabric for Minecraft 26.2](https://fabricmc.net/use/installer/). In the installer, choose Minecraft **26.2** and Fabric Loader **0.20.1 or newer**. Use the launcher's Java 25 runtime, or select Java 25 or newer in your custom launcher.
2. Use Fabric API **0.161.0+26.2** or a newer release that explicitly supports Minecraft 26.2. If you need to download it, this release also works. [Fabric API 0.161.1+26.2](https://modrinth.com/mod/fabric-api/version/cSTVVyPF)
3. Press **Win + R**, enter **%APPDATA%\.minecraft\mods**, and press Enter. Create the **mods** folder if it is missing. For a custom launcher or custom game directory, use that instance's **mods** folder.
4. Obtain **LLU-0.1.0.jar** from a [GitHub release](https://github.com/LiamGTI/Liams-Lowballing-Utilities/releases) when available, or build it from source (see below). Copy the JAR into **mods**, alongside the Fabric API JAR. Remove any older LLU or VisitorPing JAR from **mods**.
5. Launch your Fabric 26.2 profile. Join a world and run **/llu test** to check the title and sound. On Hypixel, make sure the intended guests can visit your island and that visitor messages appear in chat.

## Feature guide

<details>
<summary><strong>Visitor alerts and recent visitors</strong></summary>

Automatic alerts run on **hypixel.net** and its subdomains, including **mc.hypixel.net**. Keep LLU enabled while advertising in Hub 1. The default alert is a large green title for five seconds with a note block pling.

New visitors join the current alert while it is visible. Each arrival restarts the display timer and pulses the gold multiplier. The title shows the latest three names and a count of earlier named visitors. Duplicate messages are ignored during the group and for at least five seconds after the original message. The pling plays once per group, with a minimum of two seconds between sounds.

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src="screenshots/grouped-visitors.png" alt="Grouped alerts count arrivals close together." width="100%"><br>
      <em>Grouped alerts count arrivals close together.</em>
    </td>
    <td width="50%" align="center" valign="top">
      <img src="screenshots/recent-visitors.png" alt="Recent visitors in chat with clickable actions." width="100%"><br>
      <em>Recent visitors in chat with clickable actions.</em>
    </td>
  </tr>
</table>

</details>

<details>
<summary><strong>Pinned items and Auction House</strong></summary>

When a player uses **/show**, open chat and hover over the linked item. LLU pins the tooltip Minecraft rendered, using its original lines, formatting, and tooltip style. Click **×** while chat is open to hide the pin, then hover over the same link again to bring it back or hover over another link to replace it. You can also assign **LLU: Toggle pinned item tooltip** under **Controls → Key Binds → Miscellaneous**. It starts unbound. **/llu unpin** clears it entirely.

Open **/llu → Pinned Items** to choose a corner, scale, border, optional item icon, or auto-hide time. LLU uses the shown item's model when available, then checks the loaded SkyBlock pack and its bundled head-skin index. Indexed heads are rendered as native 3D inventory items beside the original tooltip. Minecraft loads uncached skins as needed and keeps them in its normal texture cache. No bulk preparation, NEU installation, or Hypixel API key is required.

**Auction House** in the pinned tooltip settings is on by default. A pinned item stays visible in the Auction House browser, search results, and auction views. It moves beside the menu when there is enough space. Hovered auction tooltips still appear in front so you can compare the items. Trade Checks use items selected in the trade window.

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src="screenshots/pinned-item.png" alt="Keep a shown tooltip visible." width="100%"><br>
      <em>Keep a shown tooltip visible.</em>
    </td>
    <td width="50%" align="center" valign="top">
      <img src="screenshots/auction-comparison.png" alt="Compare a pinned item to an auction listing." width="100%"><br>
      <em>Compare a pinned item to an auction listing.</em>
    </td>
  </tr>
</table>

<details>
<summary>Additional Auction House screenshot</summary>

![A pinned item stays visible while browsing the Auction House.](screenshots/auction-pinned.png)

*A pinned item stays visible while browsing the Auction House.*

</details>

</details>

<details>
<summary><strong>Trade comparison and verification</strong></summary>

Open **/llu > Guide** for setup and examples. In **Controls > Key Binds > Miscellaneous**, bind **LLU: Toggle trade item check** and **LLU: Check all offered items**. Both start unbound.

Auto-check is on by default. LLU checks items that stay in the first offer briefly. Hover over any item and use **Toggle trade item check** to deselect or reselect it. **Check all offered items** reselects all current items. For manual selection, turn **Auto-check new offers** off under **/llu > Trade Checks > Settings**.

Closing or cancelling preserves the selected items for that seller. Returning to the Hub or transferring servers clears them. `/llu trade reset <player>` clears that seller's marks during the same visit.

LLU compares **checked items only**. Coins and unchecked items are outside the comparison. Green means the UUID and item data matched. **Details only** means the item data matched without a verified UUID. If an expected UUID is unavailable in a later offer, the item is **Unverified**. Red means a checked item changed or went missing, including during the first trade. These checks use client-side item data and need no Hypixel API key.

Under **/llu > Trade Checks > Appearance**, configure status colors, scale, position, boldness, background and sound. Under **Settings**, toggle auto-check, the item list and slot badges. With the list on, enable **Show verification details** to see separate UUID and item-data results when hovering over an offered item. A stable UUID-verified match plays a ding. A stable change plays three low notes.

Trade checks cannot guarantee a scam-free trade. Always inspect the final offer before accepting.

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src="screenshots/trade-initial.png" alt="Select items in the first offer." width="100%"><br>
      <em>Select items in the first offer.</em>
    </td>
    <td width="50%" align="center" valign="top">
      <img src="screenshots/trade-warning.png" alt="Review changed or missing checked items." width="100%"><br>
      <em>Review changed or missing checked items.</em>
    </td>
  </tr>
</table>

</details>

<details>
<summary><strong>Settings, clickable commands and message matching</strong></summary>

Open **/llu** for **Visitor Alerts**, **Recent Visitors**, **Pinned Items**, **Trade Checks**, and **Guide**. Each utility has its own **Save** button. **Visitor Alerts** puts timing, sound and the message regex under **Settings**, and colors, scale and a preview under **Appearance**. **Recent Visitors** controls the chat colors, bold text and inline actions. Minecraft's Chat Settings controls chat text size. Settings live in **config/visitorping.properties** under your game directory.

<table>
  <tr>
    <td width="33%" align="center" valign="top">
      <img src="screenshots/main-menu.png" alt="Choose a utility on the LLU home screen." width="100%"><br>
      <em>Choose a utility on the LLU home screen.</em>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="screenshots/appearance-editor.png" alt="Adjust colors and styling." width="100%"><br>
      <em>Adjust colors and styling.</em>
    </td>
    <td width="33%" align="center" valign="top">
      <img src="screenshots/guide.png" alt="Expand a section in the in-game guide." width="100%"><br>
      <em>Expand a section in the in-game guide.</em>
    </td>
  </tr>
</table>

Open **Recent Visitors > Edit clickable commands** and click **Add command**. Give the action an optional label, such as **Profile**, and enter a command such as `/pv {player}`. Click **Done**, then **Save**. Previously saved commands appear in the submenu automatically. Run **/llu recent** again to see the actions below each known visitor. Hover over an action to see its full command, then click to run it. Minecraft may ask for confirmation on some server commands. Commands such as **/pv** must be available in your own client or on the server.

The default matches historical wording such as **[SkyBlock] ExampleVisitor is visiting your island!**, with optional rank tags. Live visitor alerts have been demonstrated in the Hub (see the README). If the server sends different wording, update the **Message regex** field to match the full line after formatting is removed. Use a named group written as `(?<visitor>...)` where the username appears. A pattern without that group still shows the title. The mod needs a visitor message delivered to your client to trigger an alert.

</details>

## Commands

**/llu** is the main command. **/visitorping** remains an alias for existing setups.

| Command | Action |
| --- | --- |
| `/llu` | Opens settings. |
| `/llu test` | Previews the title and sound with an example username, even when automatic alerts are disabled. |
| `/llu test group` | Previews three example visitors arriving in quick succession. |
| `/llu test show` | Adds a sample item link to local chat so you can test hovering and pinning in singleplayer. |
| `/llu test head` | Adds a text-only Harmony Rune III sample to test the indexed 3D head in singleplayer. |
| `/llu unpin` | Clears the currently pinned item tooltip. |
| `/llu inspect` | Shows the hover type and selected icon model in local chat. |
| `/llu recent` | Shows up to 10 recent visitors in local chat, with one row per username. Repeat visits move that player to the top. |
| `/llu toggle` | Enables or disables automatic alerts and saves the setting. |
| `/llu trade reset <player>` | Clears the checked items for that trade partner. |
| `/llu trade status` | Reports the last trade screen and location LLU detected. |

## Build from source

Use Java 25. From the project folder, run **.\gradlew.bat clean build** in PowerShell. The Gradle wrapper downloads Gradle and the project's dependencies on the first run. The build uses Fabric's non-obfuscated Loom plugin and Minecraft's shipped names.

The output is **build/libs/LLU-0.1.0.jar**.

## Credits and licensing

The bundled name-to-skin index is derived from the MIT-licensed [NEU item repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO). Its source commit is recorded in **head-skins.tsv**, with the license alongside it. To refresh it, download the repository ZIP for a specific commit and run **scripts/update-head-index.ps1 -Archive path-to-zip** before building.

LLU is distributed under the [MIT License](../LICENSE). Copyright (c) 2026 Liam Mullaney. The [original NEU license](../src/main/resources/assets/visitorping/NEU-LICENSE.txt) is bundled with the head-skin index in the source and release JAR.

LLU is an independent project and is not affiliated with or endorsed by Hypixel, Mojang or Microsoft. Use client-side mods at your own risk and follow the server's rules. The player initiates every configurable visitor command by clicking its link.

### Visitor alerts not appearing?

LLU relies on incoming Hypixel visitor chat messages. If alerts do not appear, check whether the normal visitor message appears in chat when someone visits your island.
