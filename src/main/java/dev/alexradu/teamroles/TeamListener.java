package dev.alexradu.teamroles;

import com.booksaw.betterTeams.customEvents.post.PostCreateTeamEvent;
import com.booksaw.betterTeams.customEvents.post.PostDisbandTeamEvent;
import com.booksaw.betterTeams.customEvents.post.PostTeamColorChangeEvent;
import com.booksaw.betterTeams.customEvents.post.PostTeamNameChangeEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

/**
 * Bridges BetterTeams' post-action events into Discord role operations.
 * Note: these are the Post* variants, so they fire after the change has
 * definitely happened and can't be cancelled out from under us.
 */
public class TeamListener implements Listener {

    private final RoleManager roles;

    public TeamListener(RoleManager roles) {
        this.roles = roles;
    }

    @EventHandler
    public void onTeamCreate(PostCreateTeamEvent event) {
        roles.createRole(event.getTeam());
    }

    @EventHandler
    public void onTeamDisband(PostDisbandTeamEvent event) {
        roles.handleDisband(event.getTeam());
    }

    @EventHandler
    public void onTeamColorChange(PostTeamColorChangeEvent event) {
        roles.updateColor(event.getTeam(), event.getNewTeamColor());
    }

    @EventHandler
    public void onTeamNameChange(PostTeamNameChangeEvent event) {
        roles.updateName(event.getTeam(), event.getNewTeamName());
    }
}
