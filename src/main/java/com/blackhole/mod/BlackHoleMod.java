package com.blackhole.mod;

import com.blackhole.mod.entity.BlackHoleEntity;
import com.blackhole.mod.entity.ModEntities;
import com.blackhole.mod.item.ModItems;
import com.blackhole.mod.network.ModNetworking;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BlackHoleMod implements ModInitializer {
    public static final String MOD_ID = "blackholemod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Black Hole Mod!");
        
        ModItems.registerItems();
        ModEntities.registerEntities();
        ModNetworking.registerServerPackets();
        
        LOGGER.info("Black Hole Mod initialized successfully!");
    }
}
