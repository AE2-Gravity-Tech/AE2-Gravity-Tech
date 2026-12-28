package com.lumina.twinstar.api;

import org.jetbrains.annotations.Nullable;

/** A machine access interface as the network's lists see it: {@link IMachine}, all the engine knows, plus its name and its machines. */
public interface IMachineAccess extends IMachine {
    /**
     * The machines this interface stands for, each as an access of its own (same settings, its own place):
     * an interface bound to several machines from afar. The same objects until the binding changes.
     */
    default java.util.List<IMachineAccess> accessPoints() {
        return java.util.List.of(this);
    }

    /** The name the player gave the interface, or null. */
    default @Nullable String interfaceName() {
        return null;
    }
}
