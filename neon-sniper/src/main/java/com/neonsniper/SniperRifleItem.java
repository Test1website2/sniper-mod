package com.neonsniper;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;

public class SniperRifleItem extends Item {
    public SniperRifleItem(Settings settings) {
        super(settings);
    }

    public static int getAmmo(ItemStack stack) {
        return stack.getOrDefault(ModComponents.AMMO, 0);
    }

    public static void setAmmo(ItemStack stack, int ammo) {
        stack.set(ModComponents.AMMO, Math.max(0, Math.min(SniperConfig.MAG_SIZE, ammo)));
    }

    /** The animation id picks the keyframe model in items/sniper_rifle.json. */
    public static void setAnim(ItemStack stack, int id) {
        stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of((float) id), List.of(), List.of(), List.of()));
    }

    /** Fabric hook: never replay the "item swapped" raise animation when only components (ammo / anim) change. */
    @Override
    public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
        return false;
    }
}
