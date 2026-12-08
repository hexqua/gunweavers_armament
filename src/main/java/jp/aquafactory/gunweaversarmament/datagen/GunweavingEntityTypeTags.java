package jp.aquafactory.gunweaversarmament.datagen;

import io.redspace.ironsspellbooks.registries.EntityRegistry;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.item.armor.SpellMarshalGunEffects;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

public final class GunweavingEntityTypeTags extends EntityTypeTagsProvider {
    public GunweavingEntityTypeTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
                                   ExistingFileHelper existingFiles) {
        super(output, lookup, GunweaversArmament.MODID, existingFiles);
    }

    @Override
    protected void addTags(@NotNull HolderLookup.Provider lookup) {
        tag(SpellMarshalGunEffects.MOUNTED_SHOOTING)
                .add(EntityType.HORSE, EntityType.DONKEY, EntityType.LLAMA, EntityRegistry.SPECTRAL_STEED.get());
    }
}
