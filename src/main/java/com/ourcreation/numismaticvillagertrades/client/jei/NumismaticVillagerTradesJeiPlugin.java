package com.ourcreation.numismaticvillagertrades.client.jei;

import com.ourcreation.numismaticvillagertrades.CreateNumismaticVillagerTrades;
import com.ourcreation.numismaticvillagertrades.NumismaticVillagerTrades;
import com.ourcreation.numismaticvillagertrades.NumismaticVillagerTrades.ProfessionTrades;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeViewerPresentation;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class NumismaticVillagerTradesJeiPlugin implements IModPlugin {
    public static final RecipeType<ProfessionTrades> VILLAGER_TRADES = RecipeType.create(
            CreateNumismaticVillagerTrades.MODID,
            "villager_trades",
            ProfessionTrades.class);

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(CreateNumismaticVillagerTrades.MODID, "jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new NumismaticVillagerTradeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var coins = TradeViewerPresentation.coinStacks();
        if (!coins.isEmpty()) {
            registration.addItemStackInfo(coins, Component.translatable(TradeViewerPresentation.COIN_INFO_DESCRIPTION_KEY));
        }
        RegistryAccess registryAccess = registryAccess();
        if (registryAccess != null) {
            registration.addRecipes(VILLAGER_TRADES, NumismaticVillagerTrades.buildProfessionTrades(registryAccess));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        TradeViewerPresentation.coinStacks()
                .forEach(stack -> registration.addRecipeCatalyst(stack, VILLAGER_TRADES));
    }

    private static RegistryAccess registryAccess() {
        if (Minecraft.getInstance().level != null) {
            return Minecraft.getInstance().level.registryAccess();
        }
        return null;
    }
}
