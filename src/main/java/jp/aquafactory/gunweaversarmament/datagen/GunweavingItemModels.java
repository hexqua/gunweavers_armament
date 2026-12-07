package jp.aquafactory.gunweaversarmament.datagen;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class GunweavingItemModels extends ItemModelProvider {
    public GunweavingItemModels(PackOutput output, ExistingFileHelper existingFiles) {
        super(output, GunweaversArmament.MODID, existingFiles);
    }

    @Override
    protected void registerModels() {
        basicItem(ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get());
        basicItem(ItemRegistry.GUNWEAVING_RUNE.get());
        basicItem(ItemRegistry.SPELL_MARSHAL_ARMOR_HAT.get());
        basicItem(ItemRegistry.SPELL_MARSHAL_TRICORNE_HAT.get());
        basicItem(ItemRegistry.SPELL_MARSHAL_ARMOR_COAT.get());
        basicItem(ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS.get());
        basicItem(ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS.get());
        registerSpellBookModels();
        withExistingParent(ItemRegistry.GUNWEAVING_UPGRADE_ORB.getId().getPath(), "item/generated")
                .texture("layer0", "irons_spellbooks:item/upgrade_orb_base")
                .texture("layer1", "irons_spellbooks:item/upgrade_orb_swirl")
                .texture("layer2", modLoc("item/upgrade_orb_gunweaving"));
        withExistingParent("scroll_gunweaving", "item/generated")
                .texture("layer0", modLoc("item/scroll_gunweaving"));
        withExistingParent("affinity_ring_gunweaving", "item/generated")
                .texture("layer0", modLoc("item/affinity_ring_gunweaving"));
    }

    private void registerSpellBookModels() {
        var shared = modLoc("item/gunweaving_spellbook_base");
        withExistingParent(ItemRegistry.GUNWEAVERS_FIELD_MANUAL.getId().getPath(), shared);
        withExistingParent(ItemRegistry.MARSHALS_SPELL_MANUAL.getId().getPath(), shared);
    }
}
