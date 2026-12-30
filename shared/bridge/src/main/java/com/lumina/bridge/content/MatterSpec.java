package com.lumina.bridge.content;

/**
 * Something an ME network holds beside items and fluids, as gravitons: it is nowhere else, and nothing falls out where it is lost. Games before 1.13 have
 * no such things; there it is an item. {@link Items#named} gives it by its full name; in the lang files it is an item everywhere, and its picture is one's.
 *
 * @param kind what a terminal can be filtered by, "graviton": the end of a lang key, ae2_gvt.key_type.graviton
 */
public record MatterSpec(String id, String kind) {
}
