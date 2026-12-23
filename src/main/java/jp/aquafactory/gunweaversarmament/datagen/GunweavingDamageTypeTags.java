package jp.aquafactory.gunweaversarmament.datagen;

import io.redspace.irons_artifice.damage.DamageSources;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.item.spellbook.FieldManualEffects;
import jp.aquafactory.gunweaversarmament.registry.MagicRegistry;
import jp.aquafactory.gunweaversarmament.registry.SchoolTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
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
        tag(DamageTypeTags.BYPASSES_COOLDOWN).add(MagicRegistry.SPARK_CHAIN);
        tag(DamageTypeTags.BYPASSES_ARMOR).add(MagicRegistry.SPARK_CHAIN);
        tag(DamageTypeTags.WITCH_RESISTANT_TO).add(MagicRegistry.SPARK_CHAIN);
        tag(FieldManualEffects.BULLET_KILLS).add(DamageSources.BULLET_DAMAGE_TYPE)
                .addOptional(ResourceLocation.fromNamespaceAndPath("artificesassortie", "oil_bullet"));
    }
}
