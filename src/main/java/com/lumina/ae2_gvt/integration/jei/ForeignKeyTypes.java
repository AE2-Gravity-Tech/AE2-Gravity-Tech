package com.lumina.ae2_gvt.integration.jei;

import appeng.api.stacks.AEKey;
import mezz.jei.api.ingredients.IIngredientType;
import org.jetbrains.annotations.Nullable;

/**
 * JEI ingredient types that addons made for their own keys: AE2 Lightning Tech's lightning has one, so a recipe's lightning can sit in a
 * slot like an item. Found by name, so the addon is not needed to compile; null for a key without one.
 */
final class ForeignKeyTypes {
    private static final String LIGHTNING_KEY = "com.moakiee.ae2lt.me.key.LightningKey";
    private static final String LIGHTNING_TYPES = "com.moakiee.ae2lt.integration.jei.LightningJeiIngredients";
    private static volatile @Nullable IIngredientType<?> lightning;
    private static volatile boolean looked;

    private ForeignKeyTypes() {
    }

    static @Nullable IIngredientType<?> of(AEKey key) {
        if (!key.getClass().getName().equals(LIGHTNING_KEY))
            return null;
        if (!looked) {
            try {
                lightning = (IIngredientType<?>) Class.forName(LIGHTNING_TYPES, false, ForeignKeyTypes.class.getClassLoader())
                        .getField("TYPE").get(null);
            } catch (ReflectiveOperationException | LinkageError e) {
                lightning = null;
            }
            looked = true;
        }
        return lightning;
    }
}
