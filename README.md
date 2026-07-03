# BetterTeamsDiscordRoles

BetterTeamsDiscordRoles keeps BetterTeams teams and Discord roles in sync through DiscordSRV. When a team is created, renamed, recolored, or disbanded, the plugin creates or updates a matching Discord role in the configured Discord server.

## What it does

- Creates a Discord role for each BetterTeams team.
- Matches the role color to the team color.
- Updates the Discord role name when the team name changes.
- Deletes or keeps the Discord role when a team is disbanded.
- Restores existing roles on startup by syncing all loaded teams.
- Persists the team-to-role mapping in `data.yml`.

## Requirements

- A Minecraft server running Purpur / Paper / Spigot-compatible 1.21+.
- [DiscordSRV](https://github.com/DiscordSRV/DiscordSRV) installed and connected.
- [BetterTeams](https://www.spigotmc.org/resources/betterteams.17129/) installed.
- Java 25 to build from source.

## Installation

1. Build the plugin jar with Maven.
2. Place the compiled jar into your server's `plugins/` folder.
3. Make sure DiscordSRV and BetterTeams are also installed.
4. Start the server once so the plugin can generate its config files.

## Configuration

The main config is `plugins/BetterTeamsDiscordRoles/config.yml`.

```yaml
role:
  name-format: "Team %team%"
  hoist: false
  mentionable: false

placement:
  anchor-role: "Foundation"
  position: BELOW

on-disband: DELETE
sync-on-startup: true
```

### Settings

- `role.name-format`: Template for generated Discord role names. Use `%team%` for the team name.
- `role.hoist`: Whether generated roles are shown separately in Discord's member list.
- `role.mentionable`: Whether members can mention the generated roles.
- `placement.anchor-role`: A Discord role name or role ID used as the placement anchor. Leave empty to keep team roles near the bottom of the list.
- `placement.position`: Set to `ABOVE` or `BELOW` to control where new team roles are inserted relative to the anchor.
- `on-disband`: `DELETE` removes the Discord role when the team is deleted, while `KEEP` leaves it behind.
- `sync-on-startup`: If `true`, the plugin creates or repairs roles for already loaded teams when DiscordSRV becomes ready.

## How it works

The plugin waits for DiscordSRV to finish connecting before it touches Discord. Once the Discord main guild is available, it registers BetterTeams event listeners and performs an optional startup sync.

Role mappings are stored by team UUID, so the plugin can repair existing roles after a restart instead of creating duplicates.

## Building from source

```bash
mvn package
```

The compiled jar is written to `target/`.

## Notes

- If role placement does not work, make sure the bot's highest role is above the anchor role.
- If DiscordSRV cannot see a main guild yet, the plugin will wait until it is ready.
- If a team was renamed or recolored while the plugin was offline, the next startup sync repairs the Discord role.
