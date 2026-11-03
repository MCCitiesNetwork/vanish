package com.minecraftcitiesnetwork.vanish.companion;

import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.incendo.cloud.brigadier.suggestion.TooltipSuggestion;
import org.incendo.cloud.bukkit.parser.OfflinePlayerParser;
import org.incendo.cloud.bukkit.parser.PlayerParser;
import org.incendo.cloud.bukkit.parser.selector.SinglePlayerSelectorParser;
import org.incendo.cloud.execution.ExecutionCoordinator;
import org.incendo.cloud.paper.LegacyPaperCommandManager;
import org.incendo.cloud.paper.PaperCommandManager;
import org.incendo.cloud.paper.util.sender.PaperSimpleSenderMapper;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.suggestion.Suggestion;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;

/**
 * Commands that suggest player names every way plugins commonly do, for the Cloud suggestion test:
 * {@code /vtcloud} through Cloud's Brigadier manager, {@code /vtcloudasync} through Cloud's legacy
 * manager with asynchronous completions, and {@code /vtbukkit} as a plain Bukkit command.
 * None of them check who may see whom: that is Vanish's job.
 */
final class SuggestionCommands {

    private SuggestionCommands() {
    }

    @SuppressWarnings("UnstableApiUsage")
    static void register(@NotNull JavaPlugin plugin) {
        PaperCommandManager<Source> modern = PaperCommandManager.builder(PaperSimpleSenderMapper.simpleSenderMapper())
                .executionCoordinator(ExecutionCoordinator.simpleCoordinator())
                .buildOnEnable(plugin);
        var root = modern.commandBuilder("vtcloud");
        modern.command(root.literal("player").required("target", PlayerParser.playerParser()));
        modern.command(root.literal("offline").required("target", OfflinePlayerParser.offlinePlayerParser()));
        modern.command(root.literal("selector").required("target", SinglePlayerSelectorParser.singlePlayerSelectorParser()));
        modern.command(root.literal("custom").required("target", StringParser.stringParser(), names(plugin, "")));
        modern.command(root.literal("team").required("target", StringParser.stringParser(), names(plugin, "team:")));
        modern.command(root.literal("tooltip").required("target", StringParser.stringParser(), tooltips(plugin)));

        LegacyPaperCommandManager<CommandSender> legacy = LegacyPaperCommandManager.createNative(plugin,
                ExecutionCoordinator.simpleCoordinator());
        legacy.registerAsynchronousCompletions();
        var asyncRoot = legacy.commandBuilder("vtcloudasync");
        legacy.command(asyncRoot.literal("player").required("target", PlayerParser.playerParser()));
        legacy.command(asyncRoot.literal("custom").required("target", StringParser.stringParser(), names(plugin, "")));

        plugin.getServer().getCommandMap().register("vtest", new Command("vtbukkit") {
            @Override
            public boolean execute(@NotNull CommandSender sender, @NotNull String label, @NotNull String @NotNull [] args) {
                return true;
            }

            @Override
            public @NotNull List<String> tabComplete(@NotNull CommandSender sender, @NotNull String alias,
                                                     @NotNull String @NotNull [] args) {
                List<String> names = new ArrayList<>();
                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    names.add(player.getName());
                }
                return names;
            }
        });
    }

    /** Every online name, unfiltered, with an optional prefix such as {@code team:}. */
    private static <C> @NotNull SuggestionProvider<C> names(@NotNull JavaPlugin plugin, @NotNull String prefix) {
        return SuggestionProvider.blocking((context, input) -> {
            List<Suggestion> suggestions = new ArrayList<>();
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                suggestions.add(Suggestion.suggestion(prefix + player.getName()));
            }
            return suggestions;
        });
    }

    /** One suggestion per online player whose text is neutral but whose tooltip names them. */
    @SuppressWarnings("UnstableApiUsage")
    private static <C> @NotNull SuggestionProvider<C> tooltips(@NotNull JavaPlugin plugin) {
        return SuggestionProvider.blocking((context, input) -> {
            List<Suggestion> suggestions = new ArrayList<>();
            int index = 0;
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                suggestions.add(TooltipSuggestion.suggestion("wave" + index++,
                        MessageComponentSerializer.message().serialize(Component.text("Wave at " + player.getName()))));
            }
            return suggestions;
        });
    }
}
