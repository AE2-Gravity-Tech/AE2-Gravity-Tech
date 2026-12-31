package com.lumina.bridge.look;

import com.lumina.bridge.effect.Brush;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** How blocks look that only an effect of the level draws, where there is no such level: in the pictures of a guide. Four corners a face, with plain colours. */
public final class Stills {
    /** By the block's id. */
    public static final Map<String, Consumer<Brush>> ALL = new LinkedHashMap<>();

    private Stills() {
    }
}
