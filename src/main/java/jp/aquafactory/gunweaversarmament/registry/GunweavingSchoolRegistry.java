package jp.aquafactory.gunweaversarmament.registry;

import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class GunweavingSchoolRegistry {
    private static final String NAME = "gunweaving";
    public static final DeferredRegister<SchoolType> SCHOOLS =
            DeferredRegister.create(SchoolRegistry.SCHOOL_REGISTRY_KEY, GunweaversArmament.MODID);
    public static final DeferredHolder<SchoolType, SchoolType> GUNWEAVING = SCHOOLS.register(NAME,
            () -> new SchoolType(ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, NAME),
                    SchoolTags.GUNWEAVING_FOCUS, Component.translatable("school.gunweaversarmament.gunweaving").withColor(0xC6CCD2),
                    AttributeRegistry.GUNWEAVING_SPELL_POWER, AttributeRegistry.GUNWEAVING_MAGIC_RESIST,
                    SoundRegistry.EVOCATION_CAST, MagicRegistry.GUNWEAVING_MAGIC));

    private GunweavingSchoolRegistry() {
    }
}
