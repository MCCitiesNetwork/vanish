package com.minecraftcitiesnetwork.vanish.paper.permission;

import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.jetbrains.annotations.NotNull;

/** Registers the level nodes for 1 to {@code max-level}, so permission plugins list them. Main thread only. */
public final class LevelPermissions {

    private static final String DESCRIPTION = "A Vanish level node, registered from max-level in settings.yml.";

    private final PluginManager pluginManager;
    private final Set<String> registered = new HashSet<>();

    public LevelPermissions(@NotNull PluginManager pluginManager) {
        this.pluginManager = pluginManager;
    }

    public void update(int maxLevel) {
        Set<String> wanted = new HashSet<>(Permissions.levelNodes(maxLevel));
        for (String node : Set.copyOf(this.registered)) {
            if (!wanted.contains(node)) {
                this.pluginManager.removePermission(node);
                this.registered.remove(node);
            }
        }
        for (String node : wanted) {
            if (this.pluginManager.getPermission(node) == null) {
                this.pluginManager.addPermission(new Permission(node, DESCRIPTION, PermissionDefault.FALSE));
                this.registered.add(node);
            }
        }
    }

    public void removeAll() {
        for (String node : this.registered) {
            this.pluginManager.removePermission(node);
        }
        this.registered.clear();
    }
}
