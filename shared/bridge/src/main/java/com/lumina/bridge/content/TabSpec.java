package com.lumina.bridge.content;

import java.util.List;

/**
 * A tab of the creative inventory. What says it belongs in a tab but is in no list comes after the rest of its own.
 *
 * @param id    the end of its lang key ("ae2_gvt" for itemGroup.ae2_gvt)
 * @param icon  the item that is its picture
 * @param items what is in it, in order, by their ids; those a version does not have are left out. One may be in several tabs
 */
public record TabSpec(String id, String icon, List<String> items) {
}
