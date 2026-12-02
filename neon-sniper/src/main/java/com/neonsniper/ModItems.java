package com.neonsniper;

import java.util.List;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public final class ModItems {
    private ModItems() {}

    public static final RegistryKey<Item> SNIPER_KEY =
            RegistryKey.of(RegistryKeys.ITEM, Identifier.of(NeonSniperMod.MOD_ID, "sniper_rifle"));

    /** No recipe, no loot table: it only exists in the creative tab (or via /give). */
    public static final Item SNIPER_RIFLE = Registry.register(Registries.ITEM, SNIPER_KEY,
            new SniperRifleItem(new Item.Settings()
                    .registryKey(SNIPER_KEY)
                    .maxCount(1)
                    .rarity(Rarity.RARE)
                    .component(ModComponents.AMMO, SniperConfig.MAG_SIZE)
                    .component(DataComponentTypes.CUSTOM_MODEL_DATA,
                            new CustomModelDataComponent(List.of(0.0f), List.of(), List.of(), List.of()))
                    .component(DataComponentTypes.LORE, new LoreComponent(List.of(
                            Text.literal("Suppressed \u2022 Adjustable scope").formatted(Formatting.AQUA),
                            Text.literal("Creative only").formatted(Formatting.DARK_GRAY))))));

    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP,
            Identifier.of(NeonSniperMod.MOD_ID, "main"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(SNIPER_RIFLE))
                    .displayName(Text.translatable("itemGroup.neonsniper"))
                    .entries((context, entries) -> entries.add(SNIPER_RIFLE))
                    .build());

    public static void init() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(SNIPER_RIFLE));
    }
}
