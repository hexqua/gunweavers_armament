package jp.aquafactory.gunweaversarmament.client.armor;

import io.redspace.irons_artifice.client.armor.GenericArmorModel;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.item.armor.SpellMarshalArmorItem;
import jp.aquafactory.gunweaversarmament.item.armor.SpellMarshalGunEffects;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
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
        if (stack.is(ItemRegistry.SPELL_MARSHAL_ARMOR_COAT)) {
            addCoatTooltip(event, stack.getDescriptionId());
        } else if (stack.is(ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS)
                || stack.is(ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS)) {
            event.addTooltipLines(tooltipLine(stack.getDescriptionId() + ".desc", ChatFormatting.GOLD));
        }
    }

    private static void addCoatTooltip(AddAttributeTooltipsEvent event, String descriptionId) {
        if (!Screen.hasShiftDown()) {
            event.addTooltipLines(tooltipLine(descriptionId + ".desc", ChatFormatting.GOLD),
                    tooltipLine(descriptionId + ".help", ChatFormatting.GRAY));
            return;
        }

        event.addTooltipLines(tooltipLine(descriptionId + ".detail.label", ChatFormatting.GOLD));
        for (var mount : BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(SpellMarshalGunEffects.MOUNTED_SHOOTING)) {
            event.addTooltipLines(Component.literal(" * ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(mount.value().getDescription().copy().withStyle(ChatFormatting.GRAY)));
        }
    }

    private static Component tooltipLine(String key, ChatFormatting color) {
        return Component.literal(" ").append(Component.translatable(key)).withStyle(color);
    }
}
