package jp.aquafactory.gunweaversarmament.datagen;

import io.redspace.ironsspellbooks.compat.Curios;
import io.redspace.ironsspellbooks.util.ModTags;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SchoolTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public final class GunweavingItemTags extends ItemTagsProvider {
    public GunweavingItemTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
                              ExistingFileHelper existingFiles) {
        super(output, lookup, CompletableFuture.completedFuture(TagLookup.empty()), GunweaversArmament.MODID, existingFiles);
    }

    @Override
    protected void addTags(@NotNull HolderLookup.Provider lookup) {
        tag(SchoolTags.GUNWEAVING_FOCUS).add(ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get());
        tag(ModTags.SCHOOL_FOCUS).addTag(SchoolTags.GUNWEAVING_FOCUS);
        tag(ModTags.INSCRIBED_RUNES).add(ItemRegistry.GUNWEAVING_RUNE.get());
        var baton = ItemRegistry.GUNWEAVERS_BATON.get();
        tag(ModTags.CAN_BE_IMBUED).add(baton);
        tag(ItemTags.VANISHING_ENCHANTABLE).add(baton);
        tag(ItemTags.create(ResourceLocation.fromNamespaceAndPath("apprenticecodex", "spellcaster_workbench_extractable"))).add(baton);
        tag(ItemTags.create(ResourceLocation.fromNamespaceAndPath("apprenticecodex", "wisdom_enchantable"))).add(baton);
        tag(ItemTags.create(ResourceLocation.fromNamespaceAndPath("apprenticecodex", "wisdom/held"))).add(baton);
        tag(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curios", Curios.SPELLBOOK_SLOT)))
                .add(ItemRegistry.GUNWEAVERS_FIELD_MANUAL.get(), ItemRegistry.MARSHALS_SPELL_MANUAL.get());
    }
}
