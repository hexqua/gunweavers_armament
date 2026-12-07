package jp.aquafactory.gunweaversarmament.item.armor;

import io.redspace.ironsspellbooks.item.armor.ImbuableChestplateArmorItem;
import io.redspace.ironsspellbooks.registries.ArmorMaterialRegistry;
import jp.aquafactory.gunweaversarmament.client.armor.SpellMarshalArmorRendering;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

public final class SpellMarshalArmorItem extends ImbuableChestplateArmorItem {
    public SpellMarshalArmorItem(Type type, Properties properties) {
        super(ArmorMaterialRegistry.SCHOOL, type, properties.durability(type.getDurability(37)),
                schoolAttributes(AttributeRegistry.GUNWEAVING_SPELL_POWER));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public GeoArmorRenderer<?> supplyRenderer() {
        return SpellMarshalArmorRendering.createRenderer(this);
    }
}
