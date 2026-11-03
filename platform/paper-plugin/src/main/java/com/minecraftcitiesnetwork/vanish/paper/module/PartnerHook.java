package com.minecraftcitiesnetwork.vanish.paper.module;

import java.util.function.Supplier;
import java.util.logging.Level;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * How an adapter module hooks into its partner plugin. It hooks only if the partner is enabled, and
 * unhooks when the partner is disabled later, which happens at runtime: DiscordSRV, for one, disables
 * itself when it has no bot token. A disabled plugin's classes may be gone, so nothing may call it.
 * Main thread only.
 */
public final class PartnerHook implements Listener {

    private final Plugin host;
    private final String partner;
    private final String module;
    private @Nullable Runnable undo;

    private PartnerHook(@NotNull Plugin host, @NotNull String partner, @NotNull String module) {
        this.host = host;
        this.partner = partner;
        this.module = module;
    }

    /**
     * @param partner  the partner plugin's name, as in its plugin.yml
     * @param register names the partner's types (the module's binding class) and returns what undoes it
     */
    public static @NotNull PartnerHook attach(@NotNull Plugin host, @NotNull String partner, @NotNull String module,
                                              @NotNull Supplier<Runnable> register) {
        PartnerHook hook = new PartnerHook(host, partner, module);
        if (!host.getServer().getPluginManager().isPluginEnabled(partner)) {
            host.getLogger().info(partner + " is not installed; " + module + " does nothing.");
            return hook;
        }
        try {
            hook.undo = register.get();
        } catch (RuntimeException | LinkageError ex) {
            host.getLogger().log(Level.SEVERE, module + " could not hook into " + partner + ".", ex);
            return hook;
        }
        host.getServer().getPluginManager().registerEvents(hook, host);
        host.getLogger().info("Hooked into " + partner + ".");
        return hook;
    }

    /** Before the partner's own disable handling runs, while its classes are still loaded. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onPluginDisable(@NotNull PluginDisableEvent event) {
        if (event.getPlugin().getName().equals(this.partner)) {
            detach();
            this.host.getLogger().info(this.partner + " was disabled; " + this.module + " unhooked.");
        }
    }

    /** Undoes the hook, if any. Safe to call more than once. */
    public void detach() {
        HandlerList.unregisterAll(this);
        Runnable current = this.undo;
        this.undo = null;
        if (current == null) {
            return;
        }
        try {
            current.run();
        } catch (RuntimeException | LinkageError ex) {
            this.host.getLogger().log(Level.WARNING, this.module + " could not fully unhook from " + this.partner + ".", ex);
        }
    }
}
