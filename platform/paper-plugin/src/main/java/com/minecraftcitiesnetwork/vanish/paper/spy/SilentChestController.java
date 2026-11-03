package com.minecraftcitiesnetwork.vanish.paper.spy;

/** The host interface a module uses to take over silent chests, as {@code openinv-adapter} does. Main thread only. */
public interface SilentChestController {

    /** Stops Vanish opening containers silently, because another plugin now does it. */
    void disable();

    /** Lets Vanish open containers silently again. */
    void enable();
}
