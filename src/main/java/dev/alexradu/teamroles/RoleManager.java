package dev.alexradu.teamroles;

import com.booksaw.betterTeams.Team;
import github.scarsz.discordsrv.DiscordSRV;
// DiscordSRV shades JDA under this relocated package — do NOT import net.dv8tion.jda directly
import github.scarsz.discordsrv.dependencies.jda.api.entities.Guild;
import github.scarsz.discordsrv.dependencies.jda.api.entities.Role;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class RoleManager {

    private final JavaPlugin plugin;
    private final File dataFile;
    private final YamlConfiguration data;

    public RoleManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
        this.data = YamlConfiguration.loadConfiguration(dataFile);
    }

    /* ------------------------------------------------------------------ */
    /* Public API (called from the listener / main class)                  */
    /* ------------------------------------------------------------------ */

    public void createRole(Team team) {
        Guild guild = guild();
        if (guild == null) {
            plugin.getLogger().warning("DiscordSRV main guild is not available; cannot create role for " + team.getName());
            return;
        }

        // If we already track a role for this team (e.g. startup sync), just repair it
        Role existing = getRole(team);
        if (existing != null) {
            String wanted = roleName(team.getName());
            if (!existing.getName().equals(wanted)) {
                existing.getManager().setName(wanted).queue();
            }
            Color wantedColor = toAwtColor(team.getColor());
            if (existing.getColor() == null || !existing.getColor().equals(wantedColor)) {
                existing.getManager().setColor(wantedColor).queue();
            }
            return;
        }

        String name = roleName(team.getName());
        guild.createRole()
                .setName(name)
                .setColor(toAwtColor(team.getColor()))
                .setHoisted(plugin.getConfig().getBoolean("role.hoist", false))
                .setMentionable(plugin.getConfig().getBoolean("role.mentionable", false))
                .queue(role -> {
                    setMapping(team.getID(), role.getId());
                    positionRole(guild, role);
                    plugin.getLogger().info("Created Discord role '" + name + "' for team " + team.getName());
                }, error -> plugin.getLogger().warning(
                        "Failed to create Discord role for team " + team.getName() + ": " + error.getMessage()));
    }

    public void handleDisband(Team team) {
        Role role = getRole(team);
        removeMapping(team.getID());
        if (role == null) {
            return;
        }
        if ("DELETE".equalsIgnoreCase(plugin.getConfig().getString("on-disband", "DELETE"))) {
            role.delete().reason("BetterTeams team disbanded").queue(
                    ok -> plugin.getLogger().info("Deleted Discord role for disbanded team " + team.getName()),
                    error -> plugin.getLogger().warning("Failed to delete role: " + error.getMessage()));
        }
    }

    public void updateColor(Team team, ChatColor newColor) {
        Role role = getRole(team);
        if (role != null) {
            role.getManager().setColor(toAwtColor(newColor)).queue();
        }
    }

    public void updateName(Team team, String newName) {
        Role role = getRole(team);
        if (role != null) {
            role.getManager().setName(roleName(newName)).queue();
        }
    }

    /** Creates/repairs roles for every currently loaded team. */
    public void syncAllTeams() {
        Map<UUID, Team> teams = Team.getTeamManager().getLoadedTeamListClone();
        plugin.getLogger().info("Syncing Discord roles for " + teams.size() + " team(s)...");
        teams.values().forEach(this::createRole);
    }

    /* ------------------------------------------------------------------ */
    /* Positioning                                                         */
    /* ------------------------------------------------------------------ */

    /**
     * Moves the role directly above or below the configured anchor role.
     * Uses a descending-order RoleOrderAction so its indices line up with
     * Guild#getRoles() (highest role first), minus the un-movable @everyone.
     */
    private void positionRole(Guild guild, Role role) {
        Role anchor = resolveAnchor(guild);
        if (anchor == null) {
            return; // no anchor configured (or not found) — leave role at the bottom
        }

        boolean above = "ABOVE".equalsIgnoreCase(
                plugin.getConfig().getString("placement.position", "BELOW"));

        // Highest -> lowest, excluding @everyone to match RoleOrderAction's list
        List<Role> ordered = guild.getRoles().stream()
                .filter(r -> !r.isPublicRole())
                .collect(Collectors.toList());

        int anchorIdx = ordered.indexOf(anchor);
        int currentIdx = ordered.indexOf(role);
        if (anchorIdx < 0) {
            return;
        }

        // In a highest-first list, "above the anchor" means taking the anchor's index
        int target = above ? anchorIdx : anchorIdx + 1;
        // Removing the role from its current slot shifts everything after it up by one
        if (currentIdx >= 0 && currentIdx < target) {
            target--;
        }
        target = Math.max(0, Math.min(target, ordered.size() - 1));

        guild.modifyRolePositions(false) // false = descending, same order as getRoles()
                .selectPosition(role)
                .moveTo(target)
                .queue(null, error -> plugin.getLogger().warning(
                        "Failed to position role '" + role.getName() + "': " + error.getMessage()
                                + " (is the bot's highest role above the anchor?)"));
    }

    private Role resolveAnchor(Guild guild) {
        String configured = plugin.getConfig().getString("placement.anchor-role", "");
        if (configured == null || configured.isBlank()) {
            return null;
        }
        if (configured.matches("\\d{17,20}")) { // looks like a snowflake ID
            Role byId = guild.getRoleById(configured);
            if (byId != null) {
                return byId;
            }
        }
        List<Role> byName = guild.getRolesByName(configured, true);
        if (byName.isEmpty()) {
            plugin.getLogger().warning("Anchor role '" + configured + "' was not found in the Discord server.");
            return null;
        }
        return byName.get(0);
    }

    /* ------------------------------------------------------------------ */
    /* Helpers                                                             */
    /* ------------------------------------------------------------------ */

    private Guild guild() {
        return DiscordSRV.getPlugin().getMainGuild();
    }

    private String roleName(String teamName) {
        return plugin.getConfig().getString("role.name-format", "Team %team%")
                .replace("%team%", teamName);
    }

    public Role getRole(Team team) {
        Guild guild = guild();
        if (guild == null) {
            return null;
        }
        String roleId = getMapping(team.getID());
        return roleId == null ? null : guild.getRoleById(roleId);
    }

    /** Maps Minecraft chat colors to their exact in-game RGB values. */
    private Color toAwtColor(ChatColor color) {
        if (color == null) {
            return new Color(0x99AAB5); // Discord's default role grey
        }
        switch (color) {
            case BLACK:        return new Color(0x000000);
            case DARK_BLUE:    return new Color(0x0000AA);
            case DARK_GREEN:   return new Color(0x00AA00);
            case DARK_AQUA:    return new Color(0x00AAAA);
            case DARK_RED:     return new Color(0xAA0000);
            case DARK_PURPLE:  return new Color(0xAA00AA);
            case GOLD:         return new Color(0xFFAA00);
            case GRAY:         return new Color(0xAAAAAA);
            case DARK_GRAY:    return new Color(0x555555);
            case BLUE:         return new Color(0x5555FF);
            case GREEN:        return new Color(0x55FF55);
            case AQUA:         return new Color(0x55FFFF);
            case RED:          return new Color(0xFF5555);
            case LIGHT_PURPLE: return new Color(0xFF55FF);
            case YELLOW:       return new Color(0xFFFF55);
            case WHITE:        return new Color(0xFFFFFF);
            default:           return new Color(0x99AAB5); // formatting codes etc.
        }
    }

    /* ------------------------------------------------------------------ */
    /* Persistence (team UUID -> role ID). Synchronized because JDA        */
    /* callbacks and BetterTeams' async events run off the main thread.    */
    /* ------------------------------------------------------------------ */

    private synchronized String getMapping(UUID teamId) {
        return data.getString("teams." + teamId);
    }

    private synchronized void setMapping(UUID teamId, String roleId) {
        data.set("teams." + teamId, roleId);
        saveData();
    }

    private synchronized void removeMapping(UUID teamId) {
        data.set("teams." + teamId, null);
        saveData();
    }

    public synchronized void saveData() {
        try {
            data.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save data.yml: " + e.getMessage());
        }
    }
}
