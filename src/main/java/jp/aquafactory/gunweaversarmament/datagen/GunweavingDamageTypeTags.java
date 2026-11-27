package jp.aquafactory.gunweaversarmament.datagen;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.MagicRegistry;
import jp.aquafactory.gunweaversarmament.registry.SchoolTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.world.damagesource.DamageType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public final class GunweavingDamageTypeTags extends TagsProvider<DamageType> {
    public GunweavingDamageTypeTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
                                    ExistingFileHelper existingFiles) {
        super(output, Registries.DAMAGE_TYPE, lookup, GunweaversArmament.MODID, existingFiles);
    }

    @Override
    protected void addTags(@NotNull HolderLookup.Provider lookup) {
        tag(SchoolTags.GUNWEAVING_MAGIC).add(MagicRegistry.GUNWEAVING_MAGIC);
        tag(Tags.DamageTypes.IS_MAGIC).addTag(SchoolTags.GUNWEAVING_MAGIC);
    }
}
