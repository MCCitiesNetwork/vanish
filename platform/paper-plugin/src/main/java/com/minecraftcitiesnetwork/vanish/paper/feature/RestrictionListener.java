package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.message.MessageKeys;
import com.minecraftcitiesnetwork.vanish.paper.settings.RestrictionSettings;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Spec section 7, "Restrictions". Each is off by default and has a bypass permission. */
public final class RestrictionListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final MessageContainer messages;

    public RestrictionListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VanishedPlayers vanished,
                               @NotNull MessageContainer messages) {
        this.settings = settings;
        this.vanished = vanished;
        this.messages = messages;
    }

    /** Whether the restriction applies: the player is vanished, the setting is on, and they lack the bypass. */
    private boolean restricted(@NotNull Player player, boolean enabled, @NotNull String bypass) {
        return enabled && this.vanished.isVanished(player.getUniqueId()) && !player.hasPermission(bypass);
    }

    private void deny(@NotNull Player player, @NotNull String key) {
        player.sendMessage(this.messages.messageFor(key));
    }

    private @NotNull RestrictionSettings restrictions() {
        return this.settings.get().restrictions();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onHit(@NotNull EntityDamageByEntityEvent event) {
        Player attacker = attacker(event);
        if (attacker != null && restricted(attacker, restrictions().preventHittingEntities(), Permissions.DAMAGE_BYPASS)) {
            event.setCancelled(true);
            deny(attacker, MessageKeys.RESTRICTION_ENTITY_HIT_DENIED);
        }
    }

    private static @Nullable Player attacker(@NotNull EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            return player;
        }
        if (event.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(@NotNull PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (restricted(player, restrictions().preventDroppingItems(), Permissions.DROP_BYPASS)) {
            event.setCancelled(true);
        } else if (restricted(player, restrictions().preventOwnInventory(), Permissions.OWN_INVENTORY_BYPASS)) {
            event.setCancelled(true);
            deny(player, MessageKeys.RESTRICTION_INVENTORY_MODIFY_DENIED);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(@NotNull BlockBreakEvent event) {
        if (restricted(event.getPlayer(), restrictions().preventBlockBreaking(), Permissions.BREAK_BYPASS)) {
            event.setCancelled(true);
            deny(event.getPlayer(), MessageKeys.RESTRICTION_BLOCK_BREAK_DENIED);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(@NotNull BlockPlaceEvent event) {
        if (restricted(event.getPlayer(), restrictions().preventBlockPlacing(), Permissions.PLACE_BYPASS)) {
            event.setCancelled(true);
            deny(event.getPlayer(), MessageKeys.RESTRICTION_BLOCK_PLACE_DENIED);
        }
    }

    @EventHandler
    public void onInteract(@NotNull PlayerInteractEvent event) {
        if (!restricted(event.getPlayer(), restrictions().preventInteract(), Permissions.INTERACT_BYPASS)) {
            return;
        }
        event.setCancelled(true);
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.PHYSICAL && block != null && !block.getType().isAir()) {
            deny(event.getPlayer(), MessageKeys.RESTRICTION_BLOCK_INTERACT_DENIED);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInventoryClick(@NotNull InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        boolean own = event.getView().getTopInventory().getType() == InventoryType.CRAFTING;
        boolean denied = own
                ? restricted(player, restrictions().preventOwnInventory(), Permissions.OWN_INVENTORY_BYPASS)
                : restricted(player, restrictions().preventOtherInventory(), Permissions.OTHER_INVENTORY_BYPASS);
        if (denied) {
            event.setCancelled(true);
            deny(player, MessageKeys.RESTRICTION_INVENTORY_MODIFY_DENIED);
            if (own) {
                player.updateInventory();
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCreative(@NotNull InventoryCreativeEvent event) {
        if (event.getWhoClicked() instanceof Player player
                && restricted(player, restrictions().preventCreativeGrab(), Permissions.CREATIVE_BYPASS)) {
            event.setResult(Event.Result.DENY);
            deny(player, MessageKeys.RESTRICTION_CREATIVE_ITEM_DENIED);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpectatorTeleport(@NotNull PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE
                && restricted(event.getPlayer(), restrictions().preventSpectatorTeleport(), Permissions.SPECTATOR_TELEPORT_BYPASS)) {
            event.setCancelled(true);
            deny(event.getPlayer(), MessageKeys.RESTRICTION_SPECTATOR_TELEPORT_DENIED);
        }
    }
}
