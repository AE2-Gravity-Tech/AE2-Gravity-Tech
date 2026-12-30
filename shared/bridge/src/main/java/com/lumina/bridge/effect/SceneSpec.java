package com.lumina.bridge.effect;

import java.util.List;

/** @param passes all it may draw with: the game wants to know them while it starts */
public record SceneSpec(List<Pass> passes, Scene scene) {
}
