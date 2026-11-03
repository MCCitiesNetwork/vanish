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
import net.kyori.adventure.text.minimessage.Context;
import net.kyori.adventure.text.minimessage.ParsingException;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
                resolvers.add(guarded(owner, provider.apply(subject), this.logger, this.failedProviders));
            } catch (RuntimeException | LinkageError ex) {
                logOnce(owner, ex, this.logger, this.failedProviders);
            }
        });
        return TagResolver.resolver(resolvers);
    }

    /**
     * A module's tags may call into its partner plugin while the message is parsed. MiniMessage would
     * swallow a failure there and show the raw tag; this shows nothing instead and logs the failure once.
     */
    static @NotNull TagResolver guarded(@NotNull String owner, @NotNull TagResolver resolver, @NotNull Logger logger,
                                        @NotNull Set<String> failed) {
        return new TagResolver() {
            @Override
            public @Nullable Tag resolve(@NotNull String name, @NotNull ArgumentQueue arguments, @NotNull Context context)
                    throws ParsingException {
                try {
                    return resolver.resolve(name, arguments, context);
                } catch (ParsingException ex) {
                    // Bad arguments in the operator's message; MiniMessage reports these itself.
                    throw ex;
                } catch (RuntimeException | LinkageError ex) {
                    logOnce(owner, ex, logger, failed);
                    return Tag.selfClosingInserting(Component.empty());
                }
            }

            @Override
            public boolean has(@NotNull String name) {
                return resolver.has(name);
            }
        };
    }

    private static void logOnce(@NotNull String owner, @NotNull Throwable error, @NotNull Logger logger,
                                @NotNull Set<String> failed) {
        if (failed.add(owner)) {
            logger.log(Level.WARNING, owner + "'s message tags failed and show nothing; further errors are not logged.", error);
        }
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
