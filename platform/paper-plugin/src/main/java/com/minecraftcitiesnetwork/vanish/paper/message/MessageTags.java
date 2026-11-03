package com.minecraftcitiesnetwork.vanish.paper.message;

import com.minecraftcitiesnetwork.pluginInfrastructure.configurate.MessageContainer;
import com.minecraftcitiesnetwork.vanish.core.format.StatColors;
import com.minecraftcitiesnetwork.vanish.core.state.Session;
import com.minecraftcitiesnetwork.vanish.core.state.Sessions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Spec section 9's tags for a message about one player, plus every module's tags. */
public final class MessageTags implements MessageTagRegistry {

    private final Sessions sessions;
    private final DoubleSupplier tps;
    private final Logger logger;
    private final Map<String, Function<Player, TagResolver>> providers = new ConcurrentHashMap<>();
    private final Set<String> failedProviders = ConcurrentHashMap.newKeySet();

    public MessageTags(@NotNull Sessions sessions, @NotNull DoubleSupplier tps, @NotNull Logger logger) {
        this.sessions = sessions;
        this.tps = tps;
        this.logger = logger;
    }

    @Override
    public void register(@NotNull String owner, @NotNull Function<Player, TagResolver> provider) {
        this.providers.put(owner, provider);
        this.failedProviders.remove(owner);
    }

    @Override
    public void unregister(@NotNull String owner) {
        this.providers.remove(owner);
    }

    int providerCount() {
        return this.providers.size();
    }

    /** Every tag for a message whose subject is this online player. Main thread. */
    public @NotNull TagResolver forSubject(@NotNull Player subject) {
        Session session = this.sessions.get(subject.getUniqueId());
        AttributeInstance maxHealth = subject.getAttribute(Attribute.MAX_HEALTH);
        SubjectStats stats = new SubjectStats(subject.getName(), subject.getPing(), this.tps.getAsDouble(),
                subject.getHealth(), maxHealth == null ? subject.getHealth() : maxHealth.getValue(),
                session == null ? 0 : session.access().useLevel(),
                session == null ? 0 : session.access().viewer().seeLevel());
        List<TagResolver> resolvers = new ArrayList<>();
        resolvers.add(builtIn(stats));
        this.providers.forEach((owner, provider) -> {
            try {
                resolvers.add(provider.apply(subject));
            } catch (RuntimeException | LinkageError ex) {
                if (this.failedProviders.add(owner)) {
                    this.logger.log(Level.WARNING, owner + "'s message tags failed and are left out; further errors are not logged.", ex);
                }
            }
        });
        return TagResolver.resolver(resolvers);
    }

    public static @NotNull TagResolver builtIn(@NotNull SubjectStats stats) {
        int ping = StatColors.cappedPing(stats.ping());
        String tps = StatColors.formatTps(stats.tps());
        String health = StatColors.formatHealth(stats.health());
        Component healthComponent = StatColors.healthColor(stats.health())
                .map(colour -> Component.text(health, NamedTextColor.NAMES.value(colour)))
                .orElse(Component.text(health));
        return TagResolver.resolver(
                MessageContainer.value("player", stats.name()),
                MessageContainer.markup("ping", Component.text(Integer.toString(ping), NamedTextColor.NAMES.value(StatColors.pingColor(ping)))),
                MessageContainer.value("plain_ping", Integer.toString(ping)),
                MessageContainer.markup("tps", Component.text(tps, NamedTextColor.NAMES.value(StatColors.tpsColor(stats.tps())))),
                MessageContainer.value("plain_tps", tps),
                MessageContainer.markup("health", healthComponent),
                MessageContainer.value("max_health", StatColors.formatHealth(stats.maxHealth())),
                MessageContainer.value("use_level", Integer.toString(stats.useLevel())),
                MessageContainer.value("see_level", Integer.toString(stats.seeLevel())));
    }
}
