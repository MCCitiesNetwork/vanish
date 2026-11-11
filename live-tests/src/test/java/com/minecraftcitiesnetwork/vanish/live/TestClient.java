package com.minecraftcitiesnetwork.vanish.live;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.time.Duration;
import net.kyori.adventure.text.Component;
import org.cloudburstmc.math.vector.Vector3d;
import org.cloudburstmc.math.vector.Vector3i;
import org.geysermc.mcprotocollib.network.ClientSession;
import org.geysermc.mcprotocollib.network.Session;
import org.geysermc.mcprotocollib.network.event.session.SessionAdapter;
import org.geysermc.mcprotocollib.network.factory.ClientNetworkSessionFactory;
import org.geysermc.mcprotocollib.network.packet.Packet;
import org.geysermc.mcprotocollib.protocol.MinecraftConstants;
import org.geysermc.mcprotocollib.protocol.MinecraftProtocol;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntry;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntryAction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.Effect;
import org.geysermc.mcprotocollib.protocol.data.game.entity.object.Direction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.Hand;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.geysermc.mcprotocollib.protocol.data.game.level.notify.GameEvent;
import org.geysermc.mcprotocollib.protocol.data.game.level.sound.SoundCategory;
import org.geysermc.mcprotocollib.protocol.data.status.ServerStatusInfo;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundCommandSuggestionsPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundLoginPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoRemovePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoUpdatePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundSystemChatPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundAddEntityPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundRemoveMobEffectPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundUpdateMobEffectPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundMoveEntityPosPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundRemoveEntitiesPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.player.ClientboundPlayerPositionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.inventory.ClientboundOpenScreenPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundBlockEventPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundGameEventPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundLevelParticlesPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.level.ClientboundSoundPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.scoreboard.ClientboundSetPlayerTeamPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundChatCommandPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundPlayerLoadedPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.ServerboundCommandSuggestionPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.inventory.ServerboundContainerClosePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.level.ServerboundAcceptTeleportationPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.level.ServerboundPlayerInputPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.serverbound.player.ServerboundUseItemOnPacket;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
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
    /** Team name to members, kept the way a vanilla client keeps them. */
    private final Map<String, Set<String>> teams = new ConcurrentHashMap<>();
    /** {@code team:name} removals a vanilla client would crash on: the name was not in that team. */
    private final List<String> impossibleTeamRemovals = new CopyOnWriteArrayList<>();
    private final Set<String> anySuggestion = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> entityIds = new ConcurrentHashMap<>();
    private final AtomicInteger playerSounds = new AtomicInteger();
    private final AtomicInteger particles = new AtomicInteger();
    private final AtomicInteger ownEntityId = new AtomicInteger(-1);
    private final AtomicReference<GameMode> ownGameMode = new AtomicReference<>();
    private final Map<UUID, GameMode> gameModes = new ConcurrentHashMap<>();
    private final Set<Effect> effects = ConcurrentHashMap.newKeySet();
    private final Set<Vector3i> blockEvents = ConcurrentHashMap.newKeySet();
    private final AtomicInteger openContainer = new AtomicInteger(-1);
    private final AtomicReference<Vector3d> position = new AtomicReference<>();
    private final AtomicInteger sequence = new AtomicInteger();
    private final AtomicBoolean loaded = new AtomicBoolean();
    private final Map<Integer, CompletableFuture<ClientboundCommandSuggestionsPacket>> pendingSuggestions = new ConcurrentHashMap<>();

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
            case ClientboundLoginPacket login -> {
                this.ownEntityId.set(login.getEntityId());
                this.ownGameMode.set(login.getCommonPlayerSpawnInfo().getGameMode());
                this.inGame.countDown();
            }
            case ClientboundGameEventPacket event when event.getNotification() == GameEvent.CHANGE_GAME_MODE ->
                    this.ownGameMode.set((GameMode) event.getValue());
            case ClientboundUpdateMobEffectPacket effect when effect.getEntityId() == this.ownEntityId.get() ->
                    this.effects.add(effect.getEffect());
            case ClientboundRemoveMobEffectPacket effect when effect.getEntityId() == this.ownEntityId.get() ->
                    this.effects.remove(effect.getEffect());
            case ClientboundBlockEventPacket block -> this.blockEvents.add(block.getPosition());
            case ClientboundOpenScreenPacket screen -> this.openContainer.set(screen.getContainerId());
            case ClientboundPlayerPositionPacket position -> {
                this.position.set(position.getPosition());
                this.session.send(new ServerboundAcceptTeleportationPacket(
                    position.getId(), position.getPosition().getX(), position.getPosition().getY(),
                        position.getPosition().getZ(), position.getYRot(), position.getXRot()));
                // A real client says it has loaded once it is placed; until then the server ignores its interactions.
                if (this.loaded.compareAndSet(false, true)) {
                    this.session.send(ServerboundPlayerLoadedPacket.INSTANCE);
                }
            }
            case ClientboundPlayerInfoUpdatePacket update -> {
                for (PlayerListEntry entry : update.getEntries()) {
                    if (update.getActions().contains(PlayerListEntryAction.ADD_PLAYER)) {
                        this.tab.add(entry.getProfileId());
                        this.everTold.add(entry.getProfileId());
                    }
                    if (update.getActions().contains(PlayerListEntryAction.UPDATE_GAME_MODE) && entry.getGameMode() != null) {
                        this.gameModes.put(entry.getProfileId(), entry.getGameMode());
                    }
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
            case ClientboundSetPlayerTeamPacket team -> track(team);
            case ClientboundSoundPacket sound when sound.getCategory() == SoundCategory.PLAYER -> this.playerSounds.incrementAndGet();
            case ClientboundLevelParticlesPacket _ -> this.particles.incrementAndGet();
            case ClientboundCommandSuggestionsPacket answer -> {
                this.anySuggestion.addAll(Arrays.asList(answer.getMatches()));
                CompletableFuture<ClientboundCommandSuggestionsPacket> pending = this.pendingSuggestions.remove(answer.getTransactionId());
                if (pending != null) {
                    pending.complete(answer);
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

    @NotNull GameMode ownGameMode() {
        GameMode mode = this.ownGameMode.get();
        if (mode == null) {
            throw new IllegalStateException(this.name + " was never told its game mode");
        }
        return mode;
    }

    @Nullable GameMode gameModeOf(@NotNull TestClient other) {
        return this.gameModes.get(other.id());
    }

    boolean hasEffect(@NotNull Effect effect) {
        return this.effects.contains(effect);
    }

    boolean sawBlockEvent(int x, int y, int z) {
        return this.blockEvents.contains(Vector3i.from(x, y, z));
    }

    boolean hasOpenScreen() {
        return this.openContainer.get() >= 0;
    }

    @NotNull Vector3d position() {
        Vector3d at = this.position.get();
        if (at == null) {
            throw new IllegalStateException(this.name + " was never told its position");
        }
        return at;
    }

    /** Two quick sneak presses and releases, as a player double-tapping shift. */
    void doubleTapSneak() {
        for (int tap = 0; tap < 2; tap++) {
            this.session.send(new ServerboundPlayerInputPacket(false, false, false, false, false, true, false));
            Await.pause(Duration.ofMillis(60));
            this.session.send(new ServerboundPlayerInputPacket(false, false, false, false, false, false, false));
            Await.pause(Duration.ofMillis(60));
        }
    }

    /** Right-clicks the top face of a block, as a player opening a chest. */
    void useBlock(int x, int y, int z) {
        this.session.send(new ServerboundUseItemOnPacket(Vector3i.from(x, y, z), Direction.UP, Hand.MAIN_HAND,
                0.5f, 1f, 0.5f, false, false, this.sequence.incrementAndGet()));
    }

    void closeScreen() {
        int container = this.openContainer.getAndSet(-1);
        if (container >= 0) {
            this.session.send(new ServerboundContainerClosePacket(container));
        }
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

    /** As the vanilla client does; it throws on removing a name from a team the name is not in. */
    private void track(@NotNull ClientboundSetPlayerTeamPacket packet) {
        List<String> players = packet.getPlayers() == null ? List.of() : Arrays.asList(packet.getPlayers());
        this.teamMembers.addAll(players);
        String team = packet.getTeamName();
        switch (packet.getAction()) {
            case CREATE -> joinTeam(team, players);
            case REMOVE -> this.teams.remove(team);
            case ADD_PLAYER -> joinTeam(team, players);
            case REMOVE_PLAYER -> {
                Set<String> members = this.teams.get(team);
                for (String player : players) {
                    if (members == null || !members.remove(player)) {
                        this.impossibleTeamRemovals.add(team + ":" + player);
                    }
                }
            }
            case UPDATE -> {
            }
        }
    }

    private void joinTeam(@NotNull String team, @NotNull List<String> players) {
        Set<String> members = this.teams.computeIfAbsent(team, key -> ConcurrentHashMap.newKeySet());
        for (String player : players) {
            this.teams.values().forEach(others -> others.remove(player));
            members.add(player);
        }
    }

    @NotNull List<String> impossibleTeamRemovals() {
        return List.copyOf(this.impossibleTeamRemovals);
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

    /** The first chat line matching the pattern in full, or an empty string. */
    @NotNull String firstChatMatching(@NotNull Pattern pattern) {
        return this.chat.stream().filter(line -> pattern.matcher(line).matches()).findFirst().orElse("");
    }

    /** Asks the server for suggestions, as a client does when the player presses Tab. */
    @NotNull List<String> suggestions(@NotNull String text) {
        ClientboundCommandSuggestionsPacket answer = askForSuggestions(text);
        return answer == null ? List.of() : Arrays.asList(answer.getMatches());
    }

    /** The plain text of each suggestion's tooltip; a suggestion without one is left out. */
    @NotNull List<String> suggestionTooltips(@NotNull String text) {
        ClientboundCommandSuggestionsPacket answer = askForSuggestions(text);
        if (answer == null) {
            return List.of();
        }
        return Arrays.stream(answer.getTooltips()).filter(Objects::nonNull).map(PlainText::of).toList();
    }

    private @Nullable ClientboundCommandSuggestionsPacket askForSuggestions(@NotNull String text) {
        int transaction = this.nextTransaction.getAndIncrement();
        CompletableFuture<ClientboundCommandSuggestionsPacket> answer = new CompletableFuture<>();
        this.pendingSuggestions.put(transaction, answer);
        this.session.send(new ServerboundCommandSuggestionPacket(transaction, text));
        try {
            return answer.get(Await.TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (TimeoutException ex) {
            // Paper sends nothing when no suggestion is left, so silence means none.
            return null;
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
