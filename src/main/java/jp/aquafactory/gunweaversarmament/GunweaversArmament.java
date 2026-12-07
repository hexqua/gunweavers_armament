package jp.aquafactory.gunweaversarmament;

import jp.aquafactory.gunweaversarmament.datagen.DataGenerators;
import jp.aquafactory.gunweaversarmament.item.spellbook.FieldManualEffects;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualAmmo;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualConfig;
import jp.aquafactory.gunweaversarmament.network.GunBurstPayload;
import jp.aquafactory.gunweaversarmament.network.GunShotPayload;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import jp.aquafactory.gunweaversarmament.registry.CreativeTabRegistry;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;

@Mod(GunweaversArmament.MODID)
public class GunweaversArmament {
    public static final String MODID = "gunweaversarmament";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GunweaversArmament(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, MarshalManualConfig.SPEC);
        MarshalManualAmmo.COMPONENTS.register(modEventBus);
        FieldManualEffects.ATTACHMENTS.register(modEventBus);
        ItemRegistry.ITEMS.register(modEventBus);
        AttributeRegistry.ATTRIBUTES.register(modEventBus);
        GunweavingSchoolRegistry.SCHOOLS.register(modEventBus);
        CreativeTabRegistry.TABS.register(modEventBus);
        SoundRegistry.SOUNDS.register(modEventBus);
        SpellRegistry.SPELLS.register(modEventBus);
        modEventBus.addListener(AttributeRegistry::modifyEntityAttributes);
        modEventBus.addListener(DataGenerators::gatherData);
        modEventBus.addListener(GunShotPayload::register);
        modEventBus.addListener(GunBurstPayload::register);
    }
}
