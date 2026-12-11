package com.grasshopper.rotp_rb;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RipplesAddon.MOD_ID)
public class RipplesAddon {
    public static final String MOD_ID = "rotp_rb";
    public static final Logger LOGGER = LoggerFactory.getLogger("RotP Mobs");

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredItem<Item> TAB_ICON =
            ITEMS.registerItem("rotp_rb_tab_icon", Item::new);

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB =
            TABS.register("rotp_rb", () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(TAB_ICON.get()))
                    .title(Component.translatable("itemGroup.rotp_rb"))
                    .displayItems((params, output) -> {
                    })
                    .build());

    public RipplesAddon(IEventBus modEventBus, ModContainer modContainer) {
        ITEMS.register(modEventBus);
        TABS.register(modEventBus);
        modEventBus.addListener(this::registerNetwork);
        modEventBus.addListener(this::registerStandConfig);
        if (net.neoforged.fml.loading.FMLEnvironment.dist
                == net.neoforged.api.distmarker.Dist.CLIENT) {
            modEventBus.addListener(com.grasshopper.rotp_rb.client.MobClientSetup::registerConfigScreenTab);
        }
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(com.grasshopper.rotp_rb.mobstand.MobAbilityBlacklist::load));
    }

    public static com.github.standobyte.jojo.config.ModConfigInterface<Object, Object,
            com.grasshopper.rotp_rb.config.MobConfig.Common> CONFIG;

    private void registerStandConfig(com.github.standobyte.jojo.config.core.RegisterRotpConfigEvent event) {
        RipplesAddon.LOGGER.info("[rotp_rb] RegisterRotpConfigEvent fired");
        CONFIG = event.registerConfig(com.grasshopper.rotp_rb.config.MobConfig.ID,
                null, null, com.grasshopper.rotp_rb.config.MobConfig.Common::new);
        RipplesAddon.LOGGER.info("[rotp_rb] CONFIG = {}", CONFIG != null);
    }

    private void registerNetwork(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        com.grasshopper.rotp_rb.network.StandPotentialSyncPayload.register(registrar);
    }

    public static ResourceLocation resLoc(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
