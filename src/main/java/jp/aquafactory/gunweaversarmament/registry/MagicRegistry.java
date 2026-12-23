package jp.aquafactory.gunweaversarmament.registry;

import io.redspace.ironsspellbooks.item.armor.UpgradeOrbType;
import io.redspace.ironsspellbooks.registries.UpgradeOrbTypeRegistry;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

public final class MagicRegistry {
    public static final ResourceKey<DamageType> GUNWEAVING_MAGIC = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "gunweaving_magic"));
    public static final ResourceKey<DamageType> SPARK_CHAIN = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "spark_chain"));
    public static final ResourceKey<UpgradeOrbType> GUNWEAVING_POWER = ResourceKey.create(
            UpgradeOrbTypeRegistry.UPGRADE_ORB_REGISTRY_KEY,
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "gunweaving_power"));

    private MagicRegistry() {
    }

    public static void bootstrapDamageTypes(BootstrapContext<DamageType> context) {
        context.register(GUNWEAVING_MAGIC,
                new DamageType("gunweaving_spell", DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, 0));
        context.register(SPARK_CHAIN, new DamageType("gunweaversarmament.spark_chain", DamageScaling.NEVER, 0));
    }

    public static void bootstrapUpgradeOrbTypes(BootstrapContext<UpgradeOrbType> context) {
        context.register(GUNWEAVING_POWER, new UpgradeOrbType(AttributeRegistry.GUNWEAVING_SPELL_POWER,
                0.05, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, ItemRegistry.GUNWEAVING_UPGRADE_ORB));
    }
}
