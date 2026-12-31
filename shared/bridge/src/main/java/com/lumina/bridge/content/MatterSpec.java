package com.lumina.bridge.content;

/**
 * Something an ME network holds beside items and fluids, as gravitons: it is nowhere else, and nothing falls out where it is lost. Games before 1.13 have
 * no such things; there it is an item. {@link Items#named} gives it by its full name; in the lang files it is an item everywhere, and its picture is one's.
 *
 * @param kind what a terminal can be filtered by, "graviton": the end of a lang key, ae2_gvt.key_type.graviton
 * @param perByte how many a byte of a storage cell holds
 * @param atOnce  how many a bus moves for one item
 * @param energy  it is FE: what a machine takes from cables a bus can give it
 */
public record MatterSpec(String id, String kind, int perByte, int atOnce, boolean energy) {
    public MatterSpec(String id, String kind) {
        this(id, kind, 8, 1, false);
    }
}
