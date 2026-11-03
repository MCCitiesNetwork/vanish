package com.minecraftcitiesnetwork.vanish.core.permission;

import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** Every permission node. Each constant is declared in paper-plugin.yml; {@code PermissionsDeclaredTest} checks it. */
public final class Permissions {

    public static final String COMMAND_TOGGLE = "vanish.command.toggle";
    public static final String COMMAND_TOGGLE_OTHERS = "vanish.command.toggle.others";
    public static final String COMMAND_TOGGLE_SILENT = "vanish.command.toggle.silent";
    public static final String COMMAND_LIST = "vanish.command.list";
    public static final String COMMAND_HELP = "vanish.command.help";
    public static final String COMMAND_RELOAD = "vanish.command.reload";
    public static final String COMMAND_PICKUPS = "vanish.command.pickups";
    public static final String COMMAND_SETLEVEL = "vanish.command.setlevel";

    public static final String SEE = "vanish.see";
    public static final String JOIN_VANISHED = "vanish.joinvanished";
    public static final String TOGGLE_PROTECTED = "vanish.toggle.protected";
    public static final String REAPPEAR_ON_QUIT_BYPASS = "vanish.reappear-on-quit.bypass";
    public static final String FLY = "vanish.fly";
    public static final String KEEP_FLY = "vanish.keepfly";
    public static final String GAMEMODE = "vanish.gamemode";
    public static final String SILENT_CHEST = "vanish.silentchest";
    public static final String SWITCH = "vanish.switch";

    public static final String DAMAGE_BYPASS = "vanish.restrictions.damage.bypass";
    public static final String DROP_BYPASS = "vanish.restrictions.drop.bypass";
    public static final String BREAK_BYPASS = "vanish.restrictions.break.bypass";
    public static final String PLACE_BYPASS = "vanish.restrictions.place.bypass";
    public static final String INTERACT_BYPASS = "vanish.restrictions.interact.bypass";
    public static final String OWN_INVENTORY_BYPASS = "vanish.restrictions.own-inventory.bypass";
    public static final String OTHER_INVENTORY_BYPASS = "vanish.restrictions.other-inventory.bypass";
    public static final String CREATIVE_BYPASS = "vanish.restrictions.creative.bypass";
    public static final String SPECTATOR_TELEPORT_BYPASS = "vanish.restrictions.spectator-teleport.bypass";
    public static final String COMMANDS_BYPASS = "vanish.restrictions.commands.bypass";

    /** Followed by a level number: {@code vanish.use.level5}. Registered at start-up from {@code max-level}. */
    public static final String USE_LEVEL_PREFIX = "vanish.use.level";
    public static final String SEE_LEVEL_PREFIX = "vanish.see.level";
    public static final String SETLEVEL_LEVEL_PREFIX = "vanish.command.setlevel.";

    private Permissions() {
    }

    /** The level nodes registered for levels 1 to {@code maxLevel}. */
    public static @NotNull List<String> levelNodes(int maxLevel) {
        List<String> nodes = new ArrayList<>();
        for (String prefix : List.of(USE_LEVEL_PREFIX, SEE_LEVEL_PREFIX, SETLEVEL_LEVEL_PREFIX)) {
            for (int level = 1; level <= maxLevel; level++) {
                nodes.add(prefix + level);
            }
        }
        return List.copyOf(nodes);
    }
}
