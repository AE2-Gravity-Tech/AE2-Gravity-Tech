package com.lumina.bridge.content;

import java.util.function.Function;

/**
 * A machine as a part on the side of an AE2 cable: {@link Site#side} says which, and what it works on is the block there. Its pictures are the part
 * and item models of the same name.
 *
 * @param id  its name in the mod
 * @param tab the creative tab, as {@link BlockSpec#tab}
 */
public record PartSpec(String id, String tab, Function<Site, Machine> machine) {
}
