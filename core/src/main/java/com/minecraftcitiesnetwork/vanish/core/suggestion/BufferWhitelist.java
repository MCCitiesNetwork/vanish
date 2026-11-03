package com.minecraftcitiesnetwork.vanish.core.suggestion;

import java.util.List;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;

/** Typed commands whose suggestions are never filtered. Each regex must match the whole buffer. */
public final class BufferWhitelist {

    private final List<Pattern> patterns;

    private BufferWhitelist(@NotNull List<Pattern> patterns) {
        this.patterns = patterns;
    }

    /** @throws java.util.regex.PatternSyntaxException if a regex is invalid */
    public static @NotNull BufferWhitelist of(@NotNull List<String> regexes) {
        return new BufferWhitelist(regexes.stream().map(Pattern::compile).toList());
    }

    public boolean matches(@NotNull String buffer) {
        for (Pattern pattern : this.patterns) {
            if (pattern.matcher(buffer).matches()) {
                return true;
            }
        }
        return false;
    }
}
