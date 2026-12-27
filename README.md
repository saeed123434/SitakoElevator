# SitakoElevator

> Smooth animated multi-floor elevator plugin with Floor Selector GUI and custom floor names for Paper 1.20.1.

**Version:** `1.0.0` · **Platform:** `Paper 1.20+` · **Java:** `17+` · **Source Files:** `8 main / 1 test`

---

## How It Works

Links vertically aligned elevator blocks into multi-floor shafts. Players jump or sneak to travel adjacent floors, or right-click to open a Floor Selector GUI displaying custom floor names, descriptions, and smooth animated transitions.

## Key Features

- Multi-floor vertical shafts with custom floor names and descriptions.
- Interactive Floor Selector GUI alongside classic jump/sneak floor travel.
- Smooth visual/audio transitions and safe destination checks.

## Commands

| Command | Usage | Description |
| :--- | :--- | :--- |
| `/elevator` | `/elevator <create|wand|edit|setname|setdesc|seticon|remove|list|gui|reload>` | Create, edit, and manage Sitako animated elevators |

## Permissions

| Permission Node | Default | Description |
| :--- | :---: | :--- |
| `sitakoelevator.use` | `true` | Allows players to ride elevators and open the Floor Selector GUI |
| `sitakoelevator.admin` | `op` | Allows creating, editing, and removing elevator floors |

## Configuration & Integrations

- `config.yml` sections: `prefix`, `animation`, `hints`, `defaults`

## Build & Installation

```bash
mvn clean package
```

1. Copy the compiled JAR from `target/` into your server's `plugins/` folder.
2. Restart the server to generate default configuration files.

---

*Part of the **TakoMC / Sitako** custom Minecraft plugin suite.*
