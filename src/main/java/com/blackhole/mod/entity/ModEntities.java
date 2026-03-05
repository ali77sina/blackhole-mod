package com.blackhole.mod.entity;

import com.blackhole.mod.BlackHoleMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModEntities {
    public static final EntityType<BlackHoleEntity> BLACK_HOLE = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(BlackHoleMod.MOD_ID, "black_hole"),
            FabricEntityTypeBuilder.<BlackHoleEntity>create(SpawnGroup.MISC, BlackHoleEntity::new)
                    .dimensions(EntityDimensions.fixed(1.0F, 1.0F))
                    .trackRangeChunks(64)
                    .trackedUpdateRate(1)
                    .build()
    );

    public static final EntityType<MissileEntity> MISSILE = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(BlackHoleMod.MOD_ID, "missile"),
            FabricEntityTypeBuilder.<MissileEntity>create(SpawnGroup.MISC, MissileEntity::new)
                    .dimensions(EntityDimensions.fixed(0.5F, 2.0F))
                    .trackRangeChunks(128)
                    .trackedUpdateRate(1)
                    .build()
    );

    public static void registerEntities() {
        BlackHoleMod.LOGGER.info("Registering entities for " + BlackHoleMod.MOD_ID);
    }
}
