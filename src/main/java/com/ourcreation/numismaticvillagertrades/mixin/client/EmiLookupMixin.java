package com.ourcreation.numismaticvillagertrades.mixin.client;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.ourcreation.numismaticvillagertrades.client.emi.VillagerTradeEmiRecipe;

import dev.emi.emi.api.stack.EmiIngredient;

/** EMI 1.1 passes the looked-up ingredient to setPages, but not to recipe widgets. */
@Pseudo
@Mixin(targets = "dev.emi.emi.api.EmiApi", remap = false)
public abstract class EmiLookupMixin {
    @Inject(method = "setPages", at = @At("RETURN"), require = 0)
    private static void numismaticVillagerTrades$rememberLookup(Map<?, ?> recipes, EmiIngredient stack, CallbackInfo ci) {
        VillagerTradeEmiRecipe.rememberLookup(recipes, stack);
    }
}
