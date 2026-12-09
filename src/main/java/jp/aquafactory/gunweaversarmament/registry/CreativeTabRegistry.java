package jp.aquafactory.gunweaversarmament.registry;

import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CreativeTabRegistry {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GunweaversArmament.MODID);

    static {
        TABS.register(GunweaversArmament.MODID, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gunweaversarmament"))
                .icon(() -> ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get().getDefaultInstance())
                .displayItems(CreativeTabRegistry::displayItems)
                .build());
    }

    private CreativeTabRegistry() {
    }

    private static void displayItems(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        addMaterials(output);
        addMagicItem(output);
        addArmor(output);
        addCurios(output);
        addSpellScrolls(output);
    }

    private static void addMaterials(CreativeModeTab.Output output) {
        output.accept(ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get());
        output.accept(ItemRegistry.GUNWEAVING_RUNE.get());
        output.accept(ItemRegistry.GUNWEAVING_UPGRADE_ORB.get());
    }

    private static void addMagicItem(CreativeModeTab.Output output) {
        output.accept(ItemRegistry.GUNWEAVERS_BATON.get());
    }

    private static void addArmor(CreativeModeTab.Output output) {
        output.accept(ItemRegistry.SPELL_MARSHAL_ARMOR_HAT.get());
        output.accept(ItemRegistry.SPELL_MARSHAL_TRICORNE_HAT.get());
        output.accept(ItemRegistry.SPELL_MARSHAL_ARMOR_COAT.get());
        output.accept(ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS.get());
        output.accept(ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS.get());
    }

    private static void addCurios(CreativeModeTab.Output output) {
        output.accept(ItemRegistry.MARSHALS_SPELL_MANUAL.get());
        output.accept(ItemRegistry.GUNWEAVERS_FIELD_MANUAL.get());
    }

    private static void addSpellScrolls(CreativeModeTab.Output output) {
        var spells = io.redspace.ironsspellbooks.api.registry.SpellRegistry.getEnabledSpells().stream()
                .filter(spell -> GunweaversArmament.MODID.equals(spell.getSpellResource().getNamespace()))
                .toList();
        for (var spell : spells) {
            for (var level = spell.getMinLevel(); level <= spell.getMaxLevel(); ++level) {
                var scrollStack = new ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.SCROLL.get());
                ISpellContainer.createScrollContainer(spell, level, scrollStack);
                output.accept(scrollStack);
            }
        }
    }
}
