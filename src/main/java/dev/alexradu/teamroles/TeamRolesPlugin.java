package dev.alexradu.teamroles;

import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.api.Subscribe;
import github.scarsz.discordsrv.api.events.DiscordReadyEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class TeamRolesPlugin extends JavaPlugin {

    private RoleManager roleManager;
    private boolean listenerRegistered = false;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        roleManager = new RoleManager(this);

        // Don't touch JDA until DiscordSRV has actually connected to Discord.
        DiscordSRV.api.subscribe(this);
    }

    @Override
    public void onDisable() {
        DiscordSRV.api.unsubscribe(this);
        if (roleManager != null) {
            roleManager.saveData();
        }
    }

    /**
     * Fired by DiscordSRV once the JDA connection is up (and again on /discordsrv reload,
     * hence the registration guard).
     */
    @Subscribe
    public void onDiscordReady(DiscordReadyEvent event) {
        if (!listenerRegistered) {
            getServer().getPluginManager().registerEvents(new TeamListener(roleManager), this);
            listenerRegistered = true;
        }

        if (getConfig().getBoolean("sync-on-startup", true)) {
            roleManager.syncAllTeams();
        }
    }
}
