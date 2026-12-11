package com.grasshopper.rotp_rb.client;

import com.github.standobyte.jojo.config.client.ConfigGuiHelper;
import com.github.standobyte.jojo.config.client.RegisterRotpConfigScreenTabEvent;
import com.github.standobyte.jojo.config.core.ModConfigType;
import com.grasshopper.rotp_rb.RipplesAddon;
import com.grasshopper.rotp_rb.config.MobConfig;

import net.minecraft.world.item.ItemStack;

public class MobClientSetup {

    public static void registerConfigScreenTab(RegisterRotpConfigScreenTabEvent event) {
        event.registerIcon(RipplesAddon.MOD_ID, new ItemStack(RipplesAddon.TAB_ICON.get()));
        event.register(RipplesAddon.MOD_ID, (screen, tab, stand) -> {
            if (tab != com.github.standobyte.jojo.config.client.ClientModSettingsScreen.ConfigTabType.COMMON) {
                return;
            }
            ConfigGuiHelper helper = new ConfigGuiHelper(screen, MobConfig.ID);
            helper.addModSettingsList(RipplesAddon.CONFIG);

            helper.addBooleanOptionButton(MobConfig.MOB_STANDS_ENABLED, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.MOB_STAND_CHANCE, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.MOB_SPAWN_AWAKEN_CHANCE, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.MOB_FLOW_CHANCE, ModConfigType.COMMON, null);
            helper.addBooleanOptionButton(MobConfig.MOB_STAND_AI, ModConfigType.COMMON, null);
            helper.addBooleanOptionButton(MobConfig.MOB_STANDS_AGGRESSIVE, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.MOB_STAND_AGGRO_RANGE, ModConfigType.COMMON, null);
            helper.addBooleanOptionButton(MobConfig.USE_ALL_ABILITIES, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.ABILITY_INTERVAL_MIN, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.ABILITY_INTERVAL_MAX, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.HOLD_RELEASE_MIN, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.HOLD_RELEASE_MAX, ModConfigType.COMMON, null);
            helper.addNumericField(MobConfig.LIVING_ARROW_POTENTIAL_CHANCE, ModConfigType.COMMON, null);
        });
    }
}
