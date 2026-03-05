package com.blackhole.mod.item;

import com.blackhole.mod.BlackHoleMod;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public class ModItems {
    public static final BlackHoleWandItem BLACK_HOLE_WAND = registerItem("black_hole_wand",
            new BlackHoleWandItem(new Item.Settings()
                    .maxCount(1)
                    .rarity(Rarity.EPIC)));

    public static final NukeLauncherItem NUKE_LAUNCHER = registerItem("nuke_launcher",
            new NukeLauncherItem(new Item.Settings()
                    .maxCount(1)
                    .rarity(Rarity.EPIC)));

    private static <T extends Item> T registerItem(String name, T item) {
        return Registry.register(Registries.ITEM, Identifier.of(BlackHoleMod.MOD_ID, name), item);
    }

    public static void registerItems() {
        BlackHoleMod.LOGGER.info("Registering items for " + BlackHoleMod.MOD_ID);

        // Add to combat creative tab
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(BLACK_HOLE_WAND);
            entries.add(NUKE_LAUNCHER);
        });
    }
}
