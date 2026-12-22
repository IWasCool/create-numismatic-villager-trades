package com.ourcreation.numismaticvillagertrades.client.rei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.ourcreation.numismaticvillagertrades.NumismaticVillagerTrades.ProfessionTrades;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeViewerPresentation;

import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryStacks;

public final class VillagerTradeReiDisplay extends BasicDisplay {
    private final ProfessionTrades profession;

    public VillagerTradeReiDisplay(ProfessionTrades profession) {
        super(inputs(profession), profession.trades().stream().map(trade -> EntryIngredient.of(EntryStacks.of(trade.result()))).toList(),
                Optional.of(profession.id()));
        this.profession = profession;
    }

    public ProfessionTrades profession() { return profession; }

    @Override
    public CategoryIdentifier<?> getCategoryIdentifier() {
        return NumismaticVillagerTradesReiPlugin.CATEGORY;
    }

    // Merchant listings represent alternative purchases, never a crafting requirement.
    @Override
    public List<EntryIngredient> getRequiredEntries() { return List.of(); }

    private static List<EntryIngredient> inputs(ProfessionTrades profession) {
        List<EntryIngredient> result = new ArrayList<>();
        profession.trades().forEach(trade -> {
            result.add(EntryIngredient.of(EntryStacks.of(trade.costA())));
            if (!trade.costB().isEmpty()) result.add(EntryIngredient.of(EntryStacks.of(trade.costB())));
        });
        TradeViewerPresentation.jobSites(profession.professionId())
                .forEach(stack -> result.add(EntryIngredient.of(EntryStacks.of(stack))));
        return List.copyOf(result);
    }
}
