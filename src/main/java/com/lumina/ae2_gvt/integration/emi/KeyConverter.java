package com.lumina.ae2_gvt.integration.emi;

import appeng.api.integrations.emi.EmiStackConverter;
import appeng.api.stacks.GenericStack;
import dev.emi.emi.api.stack.EmiStack;
import org.jetbrains.annotations.Nullable;

/** Lets AE2's EMI pattern transfer turn {@link KeyEmiStack} back into the key it stands for, so a recipe's lightning goes into the pattern. */
final class KeyConverter implements EmiStackConverter {
    private final Class<?> keyType;

    KeyConverter(Class<?> keyType) {
        this.keyType = keyType;
    }

    @Override
    public Class<?> getKeyType() {
        return keyType;
    }

    @Override
    public EmiStack toEmiStack(GenericStack stack) {
        return new KeyEmiStack(stack.what(), stack.amount());
    }

    @Override
    public @Nullable GenericStack toGenericStack(EmiStack stack) {
        return stack instanceof KeyEmiStack key ? new GenericStack(key.key(), key.getAmount()) : null;
    }
}
