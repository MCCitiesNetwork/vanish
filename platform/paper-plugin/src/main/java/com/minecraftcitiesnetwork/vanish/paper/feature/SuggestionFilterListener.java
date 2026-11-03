package com.minecraftcitiesnetwork.vanish.paper.feature;

import com.destroystokyo.paper.event.brigadier.AsyncPlayerSendSuggestionsEvent;
import com.minecraftcitiesnetwork.vanish.core.suggestion.SuggestionNameFilter;
import com.minecraftcitiesnetwork.vanish.core.visibility.VisibilityRegistry;
import com.minecraftcitiesnetwork.vanish.paper.settings.VanishSettings;
import com.mojang.brigadier.Message;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.jetbrains.annotations.NotNull;

/**
 * Spec section 8.1. Paper fires this event for every suggestion the server sends, from its tab-complete
 * threads or the main thread, so it reads only the registry and the settings reference.
 */
public final class SuggestionFilterListener implements Listener {

    private final AtomicReference<VanishSettings> settings;
    private final VisibilityRegistry registry;

    public SuggestionFilterListener(@NotNull AtomicReference<VanishSettings> settings, @NotNull VisibilityRegistry registry) {
        this.settings = settings;
        this.registry = registry;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    @SuppressWarnings("UnstableApiUsage")
    public void onSuggestions(@NotNull AsyncPlayerSendSuggestionsEvent event) {
        if (this.registry.nobodyHidden()) {
            return;
        }
        Set<String> hidden = this.registry.hiddenNamesFor(event.getPlayer().getUniqueId());
        if (hidden.isEmpty() || this.settings.get().compatibility().whitelist().matches(event.getBuffer())) {
            return;
        }
        Suggestions suggestions = event.getSuggestions();
        List<Suggestion> kept = new ArrayList<>();
        for (Suggestion suggestion : suggestions.getList()) {
            Message tooltip = suggestion.getTooltip();
            boolean mentions = SuggestionNameFilter.mentionsHiddenName(suggestion.getText(), hidden)
                    || (tooltip != null && SuggestionNameFilter.mentionsHiddenName(tooltip.getString(), hidden));
            if (!mentions) {
                kept.add(suggestion);
            }
        }
        if (kept.size() != suggestions.getList().size()) {
            event.setSuggestions(new Suggestions(suggestions.getRange(), kept));
        }
    }
}
