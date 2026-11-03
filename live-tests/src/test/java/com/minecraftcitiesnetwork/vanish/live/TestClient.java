package com.minecraftcitiesnetwork.vanish.live;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import net.kyori.adventure.text.Component;
import org.geysermc.mcprotocollib.network.ClientSession;
import org.geysermc.mcprotocollib.network.Session;
import org.geysermc.mcprotocollib.network.event.session.SessionAdapter;
import org.geysermc.mcprotocollib.network.factory.ClientNetworkSessionFactory;
import org.geysermc.mcprotocollib.network.packet.Packet;
import org.geysermc.mcprotocollib.protocol.MinecraftConstants;
import org.geysermc.mcprotocollib.protocol.MinecraftProtocol;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntry;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntryAction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.geysermc.mcprotocollib.protocol.data.game.level.sound.SoundCategory;
import org.geysermc.mcprotocollib.protocol.data.status.ServerStatusInfo;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundCommandSuggestionsPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundLoginPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoRemovePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoUpdatePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundSystemChatPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundAddEntityPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundMoveEntityPosPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundRemoveEntitiesPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerPositionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundLevelParticlesPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundSoundPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.scoreboard.ClientboundSetPlayerTeamPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundChatCommandPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundCommandSuggestionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.level.ServerboundAcceptTeleportationPacket;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Assertions;

/**
 * A real 26.3 client. It records what the server tells it about other players: the tab list, the player
 * entities it was sent, and every player it was ever told about, so a test can prove something never arrived.
 */
final class TestClient implements AutoCloseable {

    private final String name;
    private final ClientSession session;
    private final CountDownLatch inGame = new CountDownLatch(1);
    private final Set<UUID> tab = ConcurrentHashMap.newKeySet();
    private final Map<Integer, UUID> playerEntities = new ConcurrentHashMap<>();
    private final Set<UUID> everTold = ConcurrentHashMap.newKeySet();
    private final List<String> chat = new CopyOnWriteArrayList<>();
    private final AtomicInteger nextTransaction = new AtomicInteger(1);
    private final Set<Integer> movedEntities = ConcurrentHashMap.newKeySet();
    private final Set<String> teamMembers = ConcurrentHashMap.newKeySet();
    private final Set<String> anySuggestion = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> entityIds = new ConcurrentHashMap<>();
    private final AtomicInteger playerSounds = new AtomicInteger();
    private final AtomicInteger particles = new AtomicInteger();
    private final Map<Integer, CompletableFuture<List<String>>> pendingSuggestions = new ConcurrentHashMap<>();

    private TestClient(@NotNull String name, int port) {
        this.name = name;
        this.session = ClientNetworkSessionFactory.factory()
                .setRemoteSocketAddress(new InetSocketAddress("127.0.0.1", port))
                .setProtocol(new MinecraftProtocol(name))
                .create();
        this.session.addListener(new SessionAdapter() {
            @Override
            public void packetReceived(Session session, Packet packet) {
                receive(packet);
            }
        });
    }

    static @NotNull TestClient connect(@NotNull String name, int port) {
        TestClient client = new TestClient(name, port);
        client.session.connect();
        try {
            Assertions.assertTrue(client.inGame.await(30, TimeUnit.SECONDS), name + " did not reach the game");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            Assertions.fail("Interrupted while " + name + " joined");
        }
        return client;
    }

    static @NotNull UUID offlineUuid(@NotNull String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private void receive(@NotNull Packet packet) {
        switch (packet) {
            case ClientboundLoginPacket _ -> this.inGame.countDown();
            case ClientboundPlayerPositionPacket position -> this.session.send(new ServerboundAcceptTeleportationPacket(
                    position.getId(), position.getPosition().getX(), position.getPosition().getY(),
                    position.getPosition().getZ(), position.getYRot(), position.getXRot()));
            case ClientboundPlayerInfoUpdatePacket update when update.getActions().contains(PlayerListEntryAction.ADD_PLAYER) -> {
                for (PlayerListEntry entry : update.getEntries()) {
                    this.tab.add(entry.getProfileId());
                    this.everTold.add(entry.getProfileId());
                }
            }
            case ClientboundPlayerInfoRemovePacket remove -> this.tab.removeAll(remove.getProfileIds());
            case ClientboundAddEntityPacket add when add.getType() == EntityType.PLAYER -> {
                this.playerEntities.put(add.getEntityId(), add.getUuid());
                this.entityIds.put(add.getUuid(), add.getEntityId());
                this.everTold.add(add.getUuid());
            }
            case ClientboundRemoveEntitiesPacket remove -> {
                for (int id : remove.getEntityIds()) {
                    this.playerEntities.remove(id);
                }
            }
            case ClientboundSystemChatPacket message -> this.chat.add(PlainText.of(message.getContent()));
            case ClientboundMoveEntityPosPacket move -> this.movedEntities.add(move.getEntityId());
            case ClientboundSetPlayerTeamPacket team when team.getPlayers() != null -> this.teamMembers.addAll(Arrays.asList(team.getPlayers()));
            case ClientboundSoundPacket sound when sound.getCategory() == SoundCategory.PLAYER -> this.playerSounds.incrementAndGet();
            case ClientboundLevelParticlesPacket _ -> this.particles.incrementAndGet();
            case ClientboundCommandSuggestionsPacket answer -> {
                this.anySuggestion.addAll(Arrays.asList(answer.getMatches()));
                CompletableFuture<List<String>> pending = this.pendingSuggestions.remove(answer.getTransactionId());
                if (pending != null) {
                    pending.complete(Arrays.asList(answer.getMatches()));
                }
            }
            default -> {
                // Other packets are not tracked.
            }
        }
    }

    @NotNull String name() {
        return this.name;
    }

    @NotNull UUID id() {
        return offlineUuid(this.name);
    }

    boolean seesInTab(@NotNull TestClient other) {
        return this.tab.contains(other.id());
    }

    boolean seesEntity(@NotNull TestClient other) {
        return this.playerEntities.containsValue(other.id());
    }

    boolean sees(@NotNull TestClient other) {
        return seesInTab(other) && seesEntity(other);
    }

    boolean seesNothingOf(@NotNull TestClient other) {
        return !seesInTab(other) && !seesEntity(other);
    }

    /** Whether the server ever sent this client a tab entry or entity for the other player. */
    boolean wasEverToldAbout(@NotNull UUID other) {
        return this.everTold.contains(other);
    }

    boolean movedEntity(int entityId) {
        return this.movedEntities.contains(entityId);
    }

    int entityIdOf(@NotNull TestClient other) {
        Integer id = this.entityIds.get(other.id());
        if (id == null) {
            throw new IllegalStateException(this.name + " was never sent " + other.name() + "'s entity");
        }
        return id;
    }

    boolean toldOfTeamMember(@NotNull String name) {
        return this.teamMembers.contains(name);
    }

    int playerSounds() {
        return this.playerSounds.get();
    }

    int particles() {
        return this.particles.get();
    }

    boolean wasEverSuggested(@NotNull String text) {
        return this.anySuggestion.contains(text);
    }

    void forget(@NotNull UUID other) {
        this.everTold.remove(other);
    }

    void clearChat() {
        this.chat.clear();
    }

    boolean received(@NotNull String text) {
        return this.chat.stream().anyMatch(line -> line.contains(text));
    }

    /** Asks the server for suggestions, as a client does when the player presses Tab. */
    @NotNull List<String> suggestions(@NotNull String text) {
        int transaction = this.nextTransaction.getAndIncrement();
        CompletableFuture<List<String>> answer = new CompletableFuture<>();
        this.pendingSuggestions.put(transaction, answer);
        this.session.send(new ServerboundCommandSuggestionPacket(transaction, text));
        try {
            return answer.get(Await.TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (TimeoutException ex) {
            // Paper sends nothing when no suggestion is left, so silence means none.
            return List.of();
        } catch (InterruptedException | ExecutionException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Pings the server list, as the multiplayer screen does. */
    static @NotNull ServerStatusInfo ping(int port) {
        CompletableFuture<ServerStatusInfo> answer = new CompletableFuture<>();
        ClientSession pinger = ClientNetworkSessionFactory.factory()
                .setRemoteSocketAddress(new InetSocketAddress("127.0.0.1", port))
                .setProtocol(new MinecraftProtocol())
                .create();
        pinger.setFlag(MinecraftConstants.SERVER_INFO_HANDLER_KEY, (session, info) -> answer.complete(info));
        pinger.connect();
        try {
            return answer.get(Await.TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException ex) {
            throw new IllegalStateException("The server list ping got no answer", ex);
        } finally {
            pinger.disconnect(Component.text("Ping finished"));
        }
    }

    void command(@NotNull String command) {
        this.session.send(new ServerboundChatCommandPacket(command));
    }

    @Override
    public void close() {
        this.session.disconnect(Component.text("Test finished"));
    }
}
