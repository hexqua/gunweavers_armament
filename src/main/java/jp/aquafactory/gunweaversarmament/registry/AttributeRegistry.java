package jp.aquafactory.gunweaversarmament.registry;

import io.redspace.ironsspellbooks.api.attribute.MagicPercentAttribute;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AttributeRegistry {
    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(Registries.ATTRIBUTE, GunweaversArmament.MODID);
    public static final DeferredHolder<Attribute, Attribute> GUNWEAVING_SPELL_POWER = register("gunweaving_spell_power");
    public static final DeferredHolder<Attribute, Attribute> GUNWEAVING_MAGIC_RESIST = register("gunweaving_magic_resist");

    private AttributeRegistry() {
    }

    private static DeferredHolder<Attribute, Attribute> register(String name) {
        return ATTRIBUTES.register(name, () -> new MagicPercentAttribute(
                "attribute." + GunweaversArmament.MODID + "." + name, 1, -100, 100).setSyncable(true));
    }

    public static void modifyEntityAttributes(EntityAttributeModificationEvent event) {
        event.getTypes().forEach(type -> ATTRIBUTES.getEntries().forEach(attribute -> event.add(type, attribute)));
    }
}
