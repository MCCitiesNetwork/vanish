package com.minecraftcitiesnetwork.vanish.paper.spy;

import com.minecraftcitiesnetwork.vanish.api.event.PlayerShowEvent;
import com.minecraftcitiesnetwork.vanish.core.permission.Permissions;
import com.minecraftcitiesnetwork.vanish.core.spy.SilentChestSessions;
import com.minecraftcitiesnetwork.vanish.core.spy.SilentChestState;
import com.minecraftcitiesnetwork.vanish.core.state.VanishedPlayers;
import com.minecraftcitiesnetwork.vanish.paper.packet.PositionListener;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/**
 * Opens containers without the lid or sound: a vanished player is switched to spectator, which vanilla
 * does not count as an opener, and switched back when they close it, move away, quit or reappear.
 */
public final class SilentChestListener implements Listener, SilentChestController {

    private static final Set<Material> CONTAINERS = EnumSet.of(Material.CHEST, Material.TRAPPED_CHEST, Material.BARREL);

    private final Plugin plugin;
    private final AtomicReference<VanishSettings> settings;
    private final VanishedPlayers vanished;
    private final SilentChestSessions sessions;
    private final Set<UUID> switching = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean disabled = new AtomicBoolean();

    public SilentChestListener(@NotNull Plugin plugin, @NotNull AtomicReference<VanishSettings> settings,
                               @NotNull VanishedPlayers vanished, @NotNull SilentChestSessions sessions) {
        this.plugin = plugin;
        this.settings = settings;
        this.vanished = vanished;
        this.sessions = sessions;
    }

    public static boolean isSilentContainer(@NotNull Material type) {
        return CONTAINERS.contains(type) || Tag.SHULKER_BOXES.isTagged(type) || type.name().endsWith("COPPER_CHEST");
    }

    @Override
    public void disable() {
        this.disabled.set(true);
    }

    @Override
    public void enable() {
        this.disabled.set(false);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(@NotNull PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        Player player = event.getPlayer();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || block == null
                || event.useInteractedBlock() == Event.Result.DENY || !opensSilently(player)) {
            return;
        }
        if (player.isSneaking() && placing(player.getInventory().getItemInMainHand())) {
            return;
        }
        if (block.getType() == Material.ENDER_CHEST) {
            event.setCancelled(true);
            player.openInventory(player.getEnderChest());
            return;
        }
        if (!isSilentContainer(block.getType()) || !(block.getState(false) instanceof Container container)) {
            return;
        }
        event.setCancelled(true);
        this.sessions.start(player.getUniqueId(), new SilentChestState(player.getGameMode().name(), player.getAllowFlight(),
                player.isFlying(), PositionListener.of(player.getLocation())));
        switchMode(player, GameMode.SPECTATOR);
        player.openInventory(container.getInventory());
    }

    private boolean opensSilently(@NotNull Player player) {
        return !this.disabled.get() && this.settings.get().invisibility().openChestsSilently()
                && this.vanished.isVanished(player.getUniqueId()) && player.hasPermission(Permissions.SILENT_CHEST)
                && player.getGameMode() != GameMode.SPECTATOR;
    }

    private static boolean placing(@NotNull ItemStack item) {
        Material type = item.getType();
        return (type.isBlock() && !type.isAir()) || type == Material.ITEM_FRAME || type == Material.GLOW_ITEM_FRAME;
    }

    /** Spectators' clicks arrive cancelled; a player in a silent chest may still move items. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(@NotNull InventoryClickEvent event) {
        if (this.sessions.isActive(event.getWhoClicked().getUniqueId())) {
            event.setCancelled(false);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(@NotNull InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player && this.sessions.isActive(player.getUniqueId())) {
            this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> restore(player), 1L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(@NotNull PlayerMoveEvent event) {
        boolean movedTooFar = this.sessions.of(event.getPlayer().getUniqueId())
                .map(state -> SilentChestSessions.movedTooFar(state.origin(), PositionListener.of(event.getTo())))
                .orElse(false);
        if (movedTooFar) {
            restore(event.getPlayer());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpectatorTeleport(@NotNull PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE && this.sessions.isActive(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** Vanish's own switches go through even if another plugin blocks game-mode changes. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGameModeChange(@NotNull PlayerGameModeChangeEvent event) {
        if (this.switching.contains(event.getPlayer().getUniqueId())) {
            event.setCancelled(false);
        }
    }

    /** Before the reappear sequence, so its game-mode and flight rules see the real mode. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onReappear(@NotNull PlayerShowEvent event) {
        restore(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        restore(event.getPlayer());
    }

    public void restore(@NotNull Player player) {
        Optional<SilentChestState> ended = this.sessions.end(player.getUniqueId());
        if (ended.isEmpty()) {
            return;
        }
        SilentChestState state = ended.get();
        player.closeInventory();
        switchMode(player, GameMode.valueOf(state.gameMode()));
        player.setAllowFlight(state.allowFlight());
        player.setFlying(state.allowFlight() && state.flying());
    }

    /** On disable: nobody may be left in spectator. */
    public void restoreAll() {
        for (UUID id : this.sessions.active()) {
            Player player = this.plugin.getServer().getPlayer(id);
            if (player != null) {
                restore(player);
            } else {
                this.sessions.end(id);
            }
        }
    }

    public boolean isActive(@NotNull UUID player) {
        return this.sessions.isActive(player);
    }

    private void switchMode(@NotNull Player player, @NotNull GameMode mode) {
        this.switching.add(player.getUniqueId());
        try {
            player.setGameMode(mode);
        } finally {
            this.switching.remove(player.getUniqueId());
        }
    }
}
