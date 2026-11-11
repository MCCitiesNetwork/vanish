package com.minecraftcitiesnetwork.vanish.api.event;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class VanishEventsTest {

    // The events only store the player, so a test needs no server.
    private static final Player NO_PLAYER = null;

    @Test
    void aListenerCanMakeAHideSilentOrCancelIt() {
        PlayerHideEvent event = new PlayerHideEvent(NO_PLAYER, false);
        event.setSilent(true);
        event.setCancelled(true);
        Assertions.assertTrue(event.isSilent());
        Assertions.assertTrue(event.isCancelled());
    }

    @Test
    void aListenerCanMakeAShowSilentOrCancelIt() {
        PlayerShowEvent event = new PlayerShowEvent(NO_PLAYER, true);
        event.setSilent(false);
        event.setCancelled(true);
        Assertions.assertFalse(event.isSilent());
        Assertions.assertTrue(event.isCancelled());
    }

    @Test
    void theStateChangeEventCarriesItsDetails() {
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");
        PlayerVanishStateChangeEvent event = new PlayerVanishStateChangeEvent(id, "Alex", true, "Console");
        Assertions.assertEquals(id, event.playerId());
        Assertions.assertEquals("Alex", event.playerName());
        Assertions.assertTrue(event.isVanishing());
        Assertions.assertEquals(Optional.of("Console"), event.cause());
        Assertions.assertFalse(event.isCancelled());
    }

    @Test
    void postEventsReportWhetherTheChangeWasSilent() {
        Assertions.assertTrue(new PostPlayerHideEvent(NO_PLAYER, true).isSilent());
        Assertions.assertFalse(new PostPlayerShowEvent(NO_PLAYER, false).isSilent());
    }

    @Test
    void everyEventHasTheStaticHandlerListBukkitRequires() throws NoSuchMethodException {
        List<Class<?>> events = List.of(PlayerHideEvent.class, PlayerShowEvent.class, PostPlayerHideEvent.class,
                PostPlayerShowEvent.class, PlayerVanishStateChangeEvent.class, PlayerAutoVanishOnJoinEvent.class);
        for (Class<?> event : events) {
            Method method = event.getMethod("getHandlerList");
            Assertions.assertTrue(Modifier.isStatic(method.getModifiers()), event.getSimpleName());
            Assertions.assertEquals(HandlerList.class, method.getReturnType(), event.getSimpleName());
        }
    }
}
