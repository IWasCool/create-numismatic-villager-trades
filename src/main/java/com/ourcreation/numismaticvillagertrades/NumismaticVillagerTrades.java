package com.ourcreation.numismaticvillagertrades;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

public final class NumismaticVillagerTrades {
    private static final int XP = 0;
    private static final float PRICE_MULTIPLIER = 0.0F;

    private static final Map<ResourceLocation, Integer> COIN_VALUES = Map.of(
            ResourceLocation.parse("numismatics:spur"), 1, ResourceLocation.parse("numismatics:bevel"), 8,
            ResourceLocation.parse("numismatics:sprocket"), 16, ResourceLocation.parse("numismatics:cog"), 64,
            ResourceLocation.parse("numismatics:crown"), 512, ResourceLocation.parse("numismatics:sun"), 4096);

    private static final Map<String, Supplier<VillagerProfession>> PROFESSIONS = Map.ofEntries(
            Map.entry("armorer", () -> VillagerProfession.ARMORER),
            Map.entry("butcher", () -> VillagerProfession.BUTCHER),
            Map.entry("cartographer", () -> VillagerProfession.CARTOGRAPHER),
            Map.entry("cleric", () -> VillagerProfession.CLERIC),
            Map.entry("farmer", () -> VillagerProfession.FARMER),
            Map.entry("fisherman", () -> VillagerProfession.FISHERMAN),
            Map.entry("fletcher", () -> VillagerProfession.FLETCHER),
            Map.entry("leatherworker", () -> VillagerProfession.LEATHERWORKER),
            Map.entry("librarian", () -> VillagerProfession.LIBRARIAN),
            Map.entry("mason", () -> VillagerProfession.MASON),
            Map.entry("shepherd", () -> VillagerProfession.SHEPHERD),
            Map.entry("toolsmith", () -> VillagerProfession.TOOLSMITH),
            Map.entry("weaponsmith", () -> VillagerProfession.WEAPONSMITH),
            Map.entry("miner", CreateNumismaticVillagerTrades.MINER::get));

    // Resolve bundled trades once, after the item and profession registries are populated.
    private static final class Catalog {
        private static final Map<VillagerProfession, List<TradeSpec>> TRADES = loadTrades();
    }

    private NumismaticVillagerTrades() {
    }

    public static void onVillagerTrades(VillagerTradesEvent event) {
        MerchantOffers offers = buildOffers(event.getType(), event.getRegistryAccess());
        if (offers.isEmpty()) {
            return;
        }

        // Trade viewers read this table instead of the offers on a particular villager.
        // Publish the same marketplace offers, including the miner, at the novice level.
        event.getTrades().values().forEach(List::clear);
        offers.forEach(offer -> event.getTrades().get(1).add((entity, random) -> offer.copy()));
    }

    public static void onPlayerInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getLevel().isClientSide()) {
            return;
        }

        if (!(event.getTarget() instanceof Villager villager) || villager.isBaby()) {
            return;
        }

        refreshOffers(villager, villager.level().registryAccess());
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Villager villager) || villager.isBaby()) {
            return;
        }

        refreshOffers(villager, event.getLevel().registryAccess());
    }

    private static void refreshOffers(Villager villager, RegistryAccess registryAccess) {
        MerchantOffers offers = buildOffers(villager.getVillagerData().getProfession(), registryAccess);
        if (!offers.isEmpty()) {
            villager.overrideOffers(offers);
        }
    }

    private static MerchantOffers buildOffers(List<TradeSpec> trades, RegistryAccess registryAccess) {
        MerchantOffers offers = new MerchantOffers();
        offers.ensureCapacity(trades.size());
        for (TradeSpec trade : trades) {
            offers.add(trade.createOffer(registryAccess));
        }
        return offers;
    }

    public static MerchantOffers buildOffers(VillagerProfession profession, RegistryAccess registryAccess, RandomSource random) {
        return buildOffers(profession, registryAccess);
    }

    public static MerchantOffers buildOffers(VillagerProfession profession, RegistryAccess registryAccess) {
        if (!Config.ENABLE_COIN_TRADES.getAsBoolean()) {
            return new MerchantOffers();
        }

        return buildOffers(Catalog.TRADES.getOrDefault(profession, List.of()), registryAccess);
    }

    public static List<TradeDisplay> buildTradeDisplays(RegistryAccess registryAccess) {
        return buildProfessionTrades(registryAccess).stream()
                .flatMap(profession -> profession.trades().stream())
                .toList();
    }

    public static List<ProfessionTrades> buildProfessionTrades(RegistryAccess registryAccess) {
        if (!Config.ENABLE_COIN_TRADES.getAsBoolean()) {
            return List.of();
        }

        return Catalog.TRADES.entrySet().stream()
                .filter(entry -> !entry.getValue().isEmpty())
                .sorted(Comparator.comparing(entry -> BuiltInRegistries.VILLAGER_PROFESSION.getKey(entry.getKey())))
                .map(entry -> {
                    ResourceLocation professionId = BuiltInRegistries.VILLAGER_PROFESSION.getKey(entry.getKey());
                    List<TradeDisplay> displays = new ArrayList<>(entry.getValue().size());
                    for (TradeSpec trade : entry.getValue()) {
                        MerchantOffer offer = trade.createOffer(registryAccess);
                        displays.add(new TradeDisplay(professionId, offer.getBaseCostA(), offer.getCostB(), offer.getResult()));
                    }
                    return new ProfessionTrades(professionId, displays);
                })
                .toList();
    }

    private static int tradePrice(TradeSpec trade) {
        CostSpec cost = trade.costA();
        ResourceLocation coin = BuiltInRegistries.ITEM.getKey(cost.item());
        return COIN_VALUES.get(coin) * cost.count();
    }

    /** Fixed-size native viewer pages keep every offer indexed and visible on its matching page. */
    public static List<TradePage> buildTradePages(RegistryAccess registryAccess, int pageSize) {
        if (pageSize < 1) throw new IllegalArgumentException("Page size must be positive");
        List<TradePage> pages = new ArrayList<>();
        for (ProfessionTrades profession : buildProfessionTrades(registryAccess)) {
            for (int first = 0; first < profession.trades().size(); first += pageSize) {
                pages.add(new TradePage(profession.professionId(),
                        profession.trades().subList(first, Math.min(first + pageSize, profession.trades().size())),
                        first, profession.trades().size()));
            }
        }
        return List.copyOf(pages);
    }

    private static ItemStack createEnchantedBook(EnchantmentSpec enchantment, RegistryAccess registryAccess) {
        if (registryAccess == null) {
            return new ItemStack(Items.ENCHANTED_BOOK);
        }

        Holder<Enchantment> holder = registryAccess.lookupOrThrow(Registries.ENCHANTMENT).get(enchantment.key()).orElse(null);
        if (holder == null) {
            return new ItemStack(Items.BOOK);
        }

        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, enchantment.level()));
    }

    private static Map<VillagerProfession, List<TradeSpec>> loadTrades() {
        Map<VillagerProfession, List<TradeSpec>> builder = new HashMap<>();

        PROFESSIONS.forEach((name, professionSupplier) -> {
            String path = "data/" + CreateNumismaticVillagerTrades.MODID + "/trades/" + name + ".json";
            try (InputStream stream = NumismaticVillagerTrades.class.getClassLoader().getResourceAsStream(path)) {
                if (stream == null) {
                    CreateNumismaticVillagerTrades.LOGGER.warn("Missing villager trade data resource: {}", path);
                    return;
                }

                JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                builder.put(professionSupplier.get(), parseTrades(root));
            } catch (RuntimeException exception) {
                CreateNumismaticVillagerTrades.LOGGER.error("Failed to parse villager trade data for {}", name, exception);
            } catch (Exception exception) {
                CreateNumismaticVillagerTrades.LOGGER.error("Failed to load villager trade data for {}", name, exception);
            }
        });

        int count = builder.values().stream().mapToInt(List::size).sum();
        CreateNumismaticVillagerTrades.LOGGER.info("Loaded {} available numismatic villager trades for {} professions.", count, builder.size());
        return Map.copyOf(builder);
    }

    private static List<TradeSpec> parseTrades(JsonObject root) {
        List<TradeSpec> offers = new ArrayList<>();

        for (JsonElement tierElement : root.getAsJsonArray("tiers")) {
            JsonObject tier = tierElement.getAsJsonObject();
            if (tier.get("total_exp_required").getAsInt() != 0) {
                continue;
            }
            for (JsonElement groupElement : tier.getAsJsonArray("groups")) {
                JsonObject group = groupElement.getAsJsonObject();
                JsonArray trades = group.getAsJsonArray("trades");
                int selected = Math.min(group.get("num_to_select").getAsInt(), trades.size());
                for (int index = 0; index < selected; index++) {
                    TradeSpec trade = parseTrade(trades.get(index).getAsJsonObject());
                    if (trade != null) {
                        offers.add(trade);
                    }
                }
            }
        }

        // The stable sort preserves the authored order for offers at the same price.
        offers.sort(Comparator.comparingInt(NumismaticVillagerTrades::tradePrice));
        return List.copyOf(offers);
    }

    private static TradeSpec parseTrade(JsonObject trade) {
        CostSpec costA = parseCost(trade.getAsJsonObject("cost_a"));
        JsonObject secondCost = trade.getAsJsonObject("cost_b");
        CostSpec costB = secondCost == null ? null : parseCost(secondCost);
        ResultSpec result = parseResult(trade.getAsJsonObject("result"));
        if (costA == null || (secondCost != null && costB == null) || result == null) {
            return null;
        }
        int maxUses = trade.has("max_uses") ? trade.get("max_uses").getAsInt() : Config.MAX_USES.getAsInt();
        return new TradeSpec(costA, costB, result, maxUses);
    }

    private static CostSpec parseCost(JsonObject cost) {
        ResourceLocation itemId = ResourceLocation.parse(cost.get("name").getAsString());
        Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(null);
        return item == null ? null : new CostSpec(item, parseCount(cost));
    }

    private static ResultSpec parseResult(JsonObject result) {
        ResourceLocation id = ResourceLocation.parse(result.get("name").getAsString());
        EnchantmentSpec enchantment = null;
        if (result.has("functions")) {
            for (JsonElement functionElement : result.getAsJsonArray("functions")) {
                JsonObject function = functionElement.getAsJsonObject();
                if ("villagerconfig:enchant_randomly".equals(function.get("function").getAsString())) {
                    JsonArray includes = function.getAsJsonArray("include");
                    ResourceLocation enchantmentId = ResourceLocation.parse(includes.get(0).getAsString());
                    enchantment = new EnchantmentSpec(ResourceKey.create(Registries.ENCHANTMENT, enchantmentId),
                            function.get("min_level").getAsInt());
                }
            }
        }

        if (enchantment != null) {
            return new ResultSpec(Items.ENCHANTED_BOOK, 1, enchantment);
        }
        Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        int count = parseCount(result);
        return item == null || item == Items.AIR || count <= 0 ? null : new ResultSpec(item, count, null);
    }

    private static int parseCount(JsonObject entry) {
        if (!entry.has("functions")) {
            return 1;
        }

        for (JsonElement functionElement : entry.getAsJsonArray("functions")) {
            JsonObject function = functionElement.getAsJsonObject();
            if ("minecraft:set_count".equals(function.get("function").getAsString())) {
                return function.get("count").getAsInt();
            }
        }

        return 1;
    }

    private record CostSpec(Item item, int count) {
        ItemCost toItemCost() {
            return new ItemCost(item, count);
        }
    }

    private record TradeSpec(CostSpec costA, CostSpec costB, ResultSpec result, int maxUses) {
        MerchantOffer createOffer(RegistryAccess registryAccess) {
            Optional<ItemCost> secondCost = costB == null ? Optional.empty() : Optional.of(costB.toItemCost());
            return new MerchantOffer(costA.toItemCost(), secondCost, result.createStack(registryAccess),
                    maxUses, XP, PRICE_MULTIPLIER);
        }
    }

    private record ResultSpec(Item item, int count, EnchantmentSpec enchantment) {
        ItemStack createStack(RegistryAccess registryAccess) {
            return enchantment == null ? new ItemStack(item, count) : createEnchantedBook(enchantment, registryAccess);
        }
    }

    private record EnchantmentSpec(ResourceKey<Enchantment> key, int level) {
    }

    public record TradeDisplay(ResourceLocation professionId, ItemStack costA, ItemStack costB, ItemStack result) {
        public TradeDisplay {
            costA = costA.copy();
            costB = costB.copy();
            result = result.copy();
        }
    }

    public record ProfessionTrades(ResourceLocation professionId, List<TradeDisplay> trades) {
        public ProfessionTrades {
            trades = List.copyOf(trades);
        }
    }

    public record TradePage(ResourceLocation professionId, List<TradeDisplay> trades, int firstRow, int totalRows) {
        public TradePage {
            trades = List.copyOf(trades);
        }

        public ResourceLocation id() {
            return ResourceLocation.fromNamespaceAndPath(CreateNumismaticVillagerTrades.MODID,
                    "/villager_trades/" + professionId.getNamespace() + "/" + professionId.getPath()
                            + "/" + String.format(java.util.Locale.ROOT, "%04d", firstRow));
        }
    }
}
