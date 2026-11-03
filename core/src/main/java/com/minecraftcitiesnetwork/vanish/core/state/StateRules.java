package com.minecraftcitiesnetwork.vanish.core.state;

/** When a vanished player is made visible on quit or world change, and when their quit message is hidden. */
public final class StateRules {

    private StateRules() {
    }

    public static boolean reappearOnQuit(boolean vanished, boolean reappearOnQuit, boolean holdsBypass,
                                         boolean checkPermissionOnQuit, boolean mayVanish) {
        return vanished && ((reappearOnQuit && !holdsBypass) || (checkPermissionOnQuit && !mayVanish));
    }

    /**
     * A player made visible as they quit keeps their real quit message, so the leave looks normal, unless
     * {@code reappear-on-quit-hide-message} is on.
     */
    public static boolean hideQuitMessage(boolean vanished, boolean hideRealJoinQuit, boolean forcedReappear,
                                          boolean reappearOnQuitHideMessage) {
        return vanished && hideRealJoinQuit && (!forcedReappear || reappearOnQuitHideMessage);
    }

    public static boolean reappearOnWorldChange(boolean vanished, boolean reappearOnWorldChange,
                                                boolean checkPermissionOnWorldChange, boolean mayVanish) {
        return vanished && (reappearOnWorldChange || (checkPermissionOnWorldChange && !mayVanish));
    }
}
