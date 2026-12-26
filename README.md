<div align="center">

<img src="images/banner.png" alt="FancyHolograms Fabric Banner" width="100%"/>

# ✨ FancyHolograms for Fabric (Minecraft 26.3)

**Simple, lightweight, packet-based Display Entity holograms — complete 1:1 port of FancyHolograms 2.13.0 to Fabric 26.3.**

[![Minecraft](https://img.shields.io/badge/Minecraft-26.3-62B47A?style=for-the-badge&logo=minecraft&logoColor=white)](https://fabricmc.net/)
[![Fabric Loader](https://img.shields.io/badge/Fabric%20Loader-0.20.1+-DBD0B4?style=for-the-badge)](https://fabricmc.net/)
[![Fabric API](https://img.shields.io/badge/Fabric%20API-0.170.0+26.3-1E88E5?style=for-the-badge)](https://modrinth.com/mod/fabric-api)
[![Java](https://img.shields.io/badge/Java-25-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue?style=for-the-badge)](LICENSE)

</div>

---

## 🌟 Overview

**FancyHolograms-Fabric** is a full, native Fabric port of [FancyHolograms 2.13.0](https://github.com/FancyMcPlugins/FancyHolograms) built specifically for **Minecraft 26.3** (unobfuscated Mojang classes, Java 25, Fabric Loom 1.20.2).

Unlike traditional hologram mods that spawn real world entities, FancyHolograms sends **pure client-side Display Entity packets** (`TextDisplay`, `ItemDisplay`, `BlockDisplay`) directly to viewers:

- ⚡ **Zero World Entity Overhead** — holograms are never added to chunks or ticked by the world engine.
- 🖥️ **Server-Side Only** — players join with a vanilla client; no client mod installation required (also works in singleplayer & LAN!).
- 🎨 **Rich Text Formatting Built-In** — full support for **MiniMessage** tags (`<red>`, `<#RRGGBB>`, `<gradient:#ff0000:#00ff00>`, `<rainbow>`, `<b>`, `<i>`, `<u>`, `<st>`, `<obf>`, `<click:...>`, `<hover:...>`) AND **Legacy codes** (`&a`, `§l`, `&#RRGGBB`, `&x&R&R&G&G&B&B`).
- 🔄 **Dynamic Per-Player Placeholders** — built-in placeholders (`%player_name%`, `%online%`, `%max_players%`, `%tps%`, `%mspt%`, `%ping%`, `%world%`, `%player_health%`, `%player_level%`, etc.) plus automatic soft-hook into **Patbox's Text Placeholder API** if installed.
- 📁 **100% Paper `holograms.yml` Compatible** — uses the exact FancyHolograms v2 YAML format (`config/fancyholograms/holograms.yml`) and maps Paper world names (`world`, `world_nether`, `world_the_end`) seamlessly to Minecraft dimensions (`minecraft:overworld`, `minecraft:the_nether`, `minecraft:the_end`).
- 🔁 **Built-In DecentHolograms Converter** — migrate existing holograms directly with `/fancyholograms convert DecentHolograms *`.
- 🔐 **Native Fabric Permission API v1** — works with LuckPerms and permission mods out of the box, with automatic OP fallback.
- 🌐 **Full 2.13.0 Feature Parity** — client world-load detection, locale-change auto-refresh, per-player text caching, `Visibility` modes (`ALL`, `PERMISSION_REQUIRED`, `MANUAL`), Bedrock/Floodgate feature flag, and complete Developer Event API.

---

## 📸 Showcase

<div align="center">
  <img src="images/screenshots/example1.jpeg" width="48%" alt="FancyHolograms Example 1"/>
  <img src="images/screenshots/example2.jpeg" width="48%" alt="FancyHolograms Example 2"/>
  <br/>
  <img src="images/screenshots/example3.jpeg" width="48%" alt="FancyHolograms Example 3"/>
  <img src="images/screenshots/example4.jpeg" width="48%" alt="FancyHolograms Example 4"/>
</div>

---

## 📦 Installation

1. Install **Minecraft 26.3** with **Fabric Loader 0.20.1+** and **Java 25**.
2. Install **Fabric API** (`0.170.0+26.3` or newer).
3. Download `FancyHolograms-Fabric-2.13.0+mc26.3.jar` from the [**Releases**](../../releases) page.
4. Drop the JAR into your server's (or client's) `mods/` folder and start the server.
5. Configuration and holograms are stored in `config/fancyholograms/`.

> SnakeYAML is bundled inside the mod JAR via Fabric Jar-in-Jar — no extra library mods are needed!

---

## ⌨️ Commands

### Main Command: `/hologram`
**Aliases:** `/holograms`, `/holo`, `/fholo`

| Command | Description |
| :--- | :--- |
| `/hologram help` | Displays all available commands |
| `/hologram list [page]` | Lists all persistent holograms with click-to-teleport |
| `/hologram nearby <range>` | Finds all holograms within `<range>` blocks |
| `/hologram info <name>` | Shows detailed properties of a hologram |
| `/hologram teleport <name>` | Teleports you to a hologram |
| `/hologram create <text\|item\|block> <name>` | Creates a new hologram at your location |
| `/hologram remove <name>` | Permanently deletes a hologram |
| `/hologram copy <name> <newName>` | Clones a hologram to your location |

### Editing Commands: `/hologram edit <name> ...`

| Category | Subcommand | Description |
| :--- | :--- | :--- |
| **Position** | `moveHere` / `position` | Moves the hologram to your position |
| | `center` | Centers the hologram on its current block (`x.5 / z.5`) |
| | `moveTo <x> <y> <z> [yaw] [pitch]` | Moves to exact or relative coords (`~` = hologram, `~~` = player) |
| | `rotate <degrees>` | Rotates yaw (supports `~` and `~~`) |
| | `rotatepitch <degrees>` | Rotates pitch (supports `~` and `~~`) |
| **Display** | `billboard <fixed\|vertical\|horizontal\|center>` | Sets display billboard constraint |
| | `scale <x> [y] [z]` | Uniform or per-axis scaling |
| | `translate <x> [y] [z]` | Sets 3D translation offset |
| | `shadowRadius <value>` | Sets shadow radius |
| | `shadowStrength <value>` | Sets shadow strength |
| | `brightness <block\|sky> <0-15>` | Overrides block or sky light level |
| | `visibility <ALL\|PERMISSION_REQUIRED\|MANUAL>` | Configures who can see the hologram |
| | `visibilityDistance <blocks>` | Sets per-hologram view radius (`<= 0` resets to default) |
| **Text** | `addLine <text...>` | Appends a new line |
| | `setLine <line> <text...>` | Replaces an existing line (1-indexed) |
| | `removeLine <line>` | Removes a line (1-indexed) |
| | `insertBefore <line> <text...>` | Inserts a line before `<line>` |
| | `insertAfter <line> <text...>` | Inserts a line after `<line>` |
| | `background <color\|transparent\|reset\|#RRGGBB\|#AARRGGBB>` | Sets background color |
| | `textShadow <true\|false>` | Toggles text drop shadow |
| | `textAlignment <center\|left\|right>` | Sets horizontal alignment |
| | `seeThrough <true\|false>` | Toggles visibility through blocks |
| | `updateTextInterval <never\|500\|5s\|1m>` | Sets placeholder refresh interval |
| **Block** | `block <block_id>` | Sets displayed block (`diamond_block`, `minecraft:oak_log`, `GRASS_BLOCK`) |
| **Item** | `item [item_id]` | Uses held main-hand item (preserving full data components) or item ID |

### Admin Command: `/fancyholograms`

| Command | Description |
| :--- | :--- |
| `/fancyholograms save` | Forces an immediate save of all persistent holograms |
| `/fancyholograms reload` | Reloads `config.yml` and all holograms from `holograms.yml` |
| `/fancyholograms version` | Displays version and loaded hologram count |
| `/fancyholograms convert <converter> <target> [args...]` | Converts holograms (e.g. `DecentHolograms * --processIcons`) |

---

## ⚙️ Configuration

Generated at `config/fancyholograms/config.yml`:

```yaml
config_version: 1

saving:
  autosave:
    enabled: true
    interval: 15 # minutes
  save_on_changed: true

logging:
  log_level: INFO
  log_on_world_load: true
  version_notifications: true

visibility_distance: 20
register_commands: true
update_visibility_interval: 100 # ticks
refresh_holograms_on_locale_change: true

performance:
  hologram_update_interval_ms: 1000
  cache_hologram_text: true
```

---

## 🧩 Built-In Placeholders

Use these inside any `TEXT` hologram (set `updateTextInterval 1s` for live updates):

| Placeholder | Value |
| :--- | :--- |
| `%player_name%` / `%player%` | Viewer's username |
| `%player_displayname%` | Viewer's formatted display name |
| `%player_uuid%` | Viewer's UUID |
| `%player_world%` / `%world%` | Viewer's current dimension ID |
| `%player_x%`, `%player_y%`, `%player_z%` | Viewer's coordinates |
| `%player_ping%` / `%ping%` | Viewer's latency (ms) |
| `%player_health%` / `%player_max_health%` | Viewer's health |
| `%player_level%` | Viewer's XP level |
| `%online%` / `%server_online%` | Current online players |
| `%max_players%` / `%server_max_players%` | Maximum server slots |
| `%tps%` / `%server_tps%` | Server TPS |
| `%mspt%` / `%server_mspt%` | Mean tick time (ms) |

*Additionally, if **Text Placeholder API** (`placeholder-api`) is installed, its placeholders are automatically resolved too!*

---

## 👨‍💻 Developer API

Other Fabric mods can create, modify, and listen to holograms programmatically:

```java
import de.oliver.fancyholograms.api.FancyHologramsPlugin;
import de.oliver.fancyholograms.api.data.HologramLocation;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.events.HologramCreateEvent;
import de.oliver.fancyholograms.api.hologram.Hologram;

// Create a hologram via API
TextHologramData data = new TextHologramData("welcome", new HologramLocation("minecraft:overworld", 0, 80, 0));
data.setText(List.of("<gradient:#00c6ff:#0072ff><b>Welcome, %player_name%!</b></gradient>"));
data.setPersistent(false);

Hologram holo = FancyHologramsPlugin.get().getHologramManager().create(data);
FancyHologramsPlugin.get().getHologramManager().addHologram(holo);

// Subscribe to Fabric events
HologramCreateEvent.EVENT.register(event -> {
    // Inspect or cancel via event.setCancelled(true)
});
```

---

## 🛠️ Building from Source

Requires **Java 25**:

```bash
git clone https://github.com/phantom4ik-ui/FancyHolograms-Fabric.git
cd FancyHolograms-Fabric
./gradlew build
```

Built JARs are placed in `build/libs/`.

---

## 📜 Credits & License

- **Original Plugin:** [FancyHolograms](https://github.com/FancyMcPlugins/FancyHolograms) by **Oliver (FancyInnovations)** — licensed under **GPL-3.0**.
- **Fabric 26.3 Port:** [phantom4ik-ui](https://github.com/phantom4ik-ui).

Licensed under the [GNU General Public License v3.0](LICENSE).
