package jp.aquafactory.gunweaversarmament.datagen;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.loaders.SeparateTransformsModelBuilder;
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
        registerSpellBookModel(ItemRegistry.GUNWEAVERS_FIELD_MANUAL.getId().getPath());
        registerSpellBookModel(ItemRegistry.MARSHALS_SPELL_MANUAL.getId().getPath());
        withExistingParent(ItemRegistry.GUNWEAVING_UPGRADE_ORB.getId().getPath(), "item/generated")
                .texture("layer0", "irons_spellbooks:item/upgrade_orb_base")
                .texture("layer1", "irons_spellbooks:item/upgrade_orb_swirl")
                .texture("layer2", modLoc("item/upgrade_orb_gunweaving"));
        withExistingParent("scroll_gunweaving", "item/generated")
                .texture("layer0", modLoc("item/scroll_gunweaving"));
        withExistingParent("affinity_ring_gunweaving", "item/generated")
                .texture("layer0", modLoc("item/affinity_ring_gunweaving"));
    }

    private void registerSpellBookModel(String path) {
        withExistingParent(path, "item/handheld")
                .customLoader(SeparateTransformsModelBuilder::begin)
                .base(nested().parent(getExistingFile(modLoc("item/gunweaving_spellbook_base"))))
                .perspective(ItemDisplayContext.GUI, nested()
                        .parent(getExistingFile(mcLoc("item/generated")))
                        .texture("layer0", modLoc("item/" + path)));
    }
}
