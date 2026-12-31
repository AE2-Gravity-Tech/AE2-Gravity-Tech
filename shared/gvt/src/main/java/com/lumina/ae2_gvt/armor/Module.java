package com.lumina.ae2_gvt.armor;

import com.lumina.bridge.content.Wear.Piece;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** What can be built into the antigravity armour, each into the pieces it fits. */
enum Module {
    MOVE_SPEED(Piece.LEGS), JUMP_HEIGHT(Piece.FEET), STEP_ASSIST(Piece.FEET), SWIM_SPEED(Piece.LEGS), FLIGHT_DRIFT(Piece.FEET), PHASE(Piece.LEGS), DASH(Piece.FEET),
    MAGNET(Piece.CHEST), AUTO_STOCK(Piece.CHEST), PORTABLE_WORKBENCH(Piece.CHEST), REACH(Piece.HEAD), PICK_CRAFT(Piece.HEAD), RECHARGE(Piece.CHEST),
    FIRE_RESISTANCE(Piece.CHEST), LAVA_IMMUNITY(Piece.CHEST), WATER_BREATHING(Piece.HEAD), MAX_HEALTH(Piece.CHEST), EVASION(Piece.LEGS), REGENERATION(Piece.CHEST),
    STRENGTH(Piece.CHEST), ATTACK_SPEED(Piece.CHEST), DAMAGE_REDUCTION(Piece.CHEST), THORNS(Piece.CHEST), UNDYING(Piece.CHEST), SHIELD(Piece.CHEST),
    LUCK(Piece.HEAD), NIGHT_VISION(Piece.HEAD), AUTO_FEED(Piece.HEAD), SATURATION(Piece.HEAD), CLEANSE(Piece.CHEST), DIG_AFFINITY(Piece.CHEST);

    final Set<Piece> fits;

    Module(Piece... fits) {
        this.fits = EnumSet.copyOf(java.util.Arrays.asList(fits));
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String item() {
        return "armor_module_" + id();
    }
}
