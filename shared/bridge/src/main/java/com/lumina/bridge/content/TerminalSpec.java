package com.lumina.bridge.content;

import com.lumina.bridge.screen.View;

import java.util.function.Function;
import java.util.function.Supplier;

/**
 * AE2's pattern terminal with more to it, on a cable or to carry: its list, its search and its writing of patterns are AE2's own. It always writes for
 * machines: there is no choice of kinds.
 *
 * @param id       its name in the mod
 * @param tab      the creative tab, as {@link BlockSpec#tab}
 * @param wireless one to carry; its pictures, power and link to a network are as AE2's wireless terminal's
 * @param terminal what it does besides, on the server, one for each time it is opened
 * @param view     buttons only: each version has places for two of them beside the pattern
 */
public record TerminalSpec(String id, String tab, boolean wireless, Function<TerminalSite, Terminal> terminal, Supplier<View> view) {
}
