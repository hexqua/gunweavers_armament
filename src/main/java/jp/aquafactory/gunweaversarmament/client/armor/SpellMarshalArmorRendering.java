package jp.aquafactory.gunweaversarmament.client.armor;

import io.redspace.irons_artifice.client.armor.GenericArmorModel;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.item.armor.SpellMarshalArmorItem;
import jp.aquafactory.gunweaversarmament.item.armor.SpellMarshalGunEffects;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddAttributeTooltipsEvent;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

@EventBusSubscriber(modid = GunweaversArmament.MODID, value = Dist.CLIENT)
public final class SpellMarshalArmorRendering {
    private SpellMarshalArmorRendering() {
    }

    public static GeoArmorRenderer<SpellMarshalArmorItem> createRenderer(SpellMarshalArmorItem item) {
        String name = item == ItemRegistry.SPELL_MARSHAL_TRICORNE_HAT.get()
                ? "spell_marshal_tricorne" : "spell_marshal_armor";
        return new GeoArmorRenderer<>(new GenericArmorModel<SpellMarshalArmorItem>(
                ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "geo/" + name + ".geo.json"),
                ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "textures/geo/" + name + ".png")));
    }

    @SubscribeEvent
    public static void addTooltip(AddAttributeTooltipsEvent event) {
        var stack = event.getStack();
        Component effect;
        if (stack.is(ItemRegistry.SPELL_MARSHAL_ARMOR_COAT)) {
            effect = Component.translatable(stack.getDescriptionId() + ".desc", SpellMarshalGunEffects.DRAW_WINDOW_TICKS / 20);
        } else if (stack.is(ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS) || stack.is(ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS)) {
            effect = Component.translatable(stack.getDescriptionId() + ".desc");
        } else {
            return;
        }
        event.addTooltipLines(Component.literal(" ").append(effect).withStyle(ChatFormatting.GOLD));
    }
}
