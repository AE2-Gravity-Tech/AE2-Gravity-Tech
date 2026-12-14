package com.lumina.ae2_gvt.mixins;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;

import appeng.client.gui.NumberEntryType;
import appeng.client.gui.widgets.ConfirmableTextField;
import appeng.client.gui.widgets.NumberEntryWidget;
import com.lumina.ae2_gvt.client.screen.AmountEntry;
import com.lumina.corelib.util.AmountParser;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = NumberEntryWidget.class, remap = false)
public abstract class NumberEntryWidgetMixin implements AmountEntry {
    @Shadow @Final private ConfirmableTextField textField;
    @Shadow @Final private DecimalFormat decimalFormat;
    @Shadow public abstract NumberEntryType getType();
    @Unique private boolean ae2_gvt$amounts;

    @Override
    public void ae2_gvt$enableAmounts() {
        ae2_gvt$amounts = true;
        textField.setMaxLength(200);
        // AE2 writes back the initial value and every button step. Keep its separators round-trippable.
        decimalFormat.setDecimalFormatSymbols(DecimalFormatSymbols.getInstance(Locale.ROOT));
    }

    /** Validation, +/- buttons and submission all read this same display-unit value. */
    @Inject(method = "getValueInternal", at = @At("HEAD"), cancellable = true)
    private void ae2_gvt$parseAmount(CallbackInfoReturnable<Optional<BigDecimal>> result) {
        if (ae2_gvt$amounts)
            result.setReturnValue(Optional.ofNullable(AmountParser.parseDisplay(textField.getValue(), getType().amountPerUnit())));
    }
}
