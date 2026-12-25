package jp.aquafactory.gunweaversarmament;

import jp.aquafactory.gunweaversarmament.config.ServerConfig;
import jp.aquafactory.gunweaversarmament.datagen.DataGenerators;
import jp.aquafactory.gunweaversarmament.item.spellbook.FieldManualEffects;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualAmmo;
import jp.aquafactory.gunweaversarmament.network.FragileSpotPayload;
import jp.aquafactory.gunweaversarmament.network.GunBurstPayload;
import jp.aquafactory.gunweaversarmament.network.GunShotPayload;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import jp.aquafactory.gunweaversarmament.registry.CreativeTabRegistry;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import jp.aquafactory.gunweaversarmament.spell.attachfragile.FragileSpotHandler;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(GunweaversArmament.MODID)
public class GunweaversArmament {
    public static final String MODID = "gunweaversarmament";

    public GunweaversArmament(IEventBus modEventBus, ModContainer modContainer) {
        ServerConfig.register(modContainer);
        MarshalManualAmmo.COMPONENTS.register(modEventBus);
        FieldManualEffects.ATTACHMENTS.register(modEventBus);
        FragileSpotHandler.ATTACHMENTS.register(modEventBus);
        ItemRegistry.ITEMS.register(modEventBus);
        AttributeRegistry.ATTRIBUTES.register(modEventBus);
        GunweavingSchoolRegistry.SCHOOLS.register(modEventBus);
        CreativeTabRegistry.TABS.register(modEventBus);
        SoundRegistry.SOUNDS.register(modEventBus);
        SpellRegistry.SPELLS.register(modEventBus);
        modEventBus.addListener(AttributeRegistry::modifyEntityAttributes);
        modEventBus.addListener(DataGenerators::gatherData);
        modEventBus.addListener(FragileSpotPayload::register);
        modEventBus.addListener(GunShotPayload::register);
        modEventBus.addListener(GunBurstPayload::register);
    }
}
