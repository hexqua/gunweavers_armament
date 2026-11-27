package jp.aquafactory.gunweaversarmament.datagen;

import com.mojang.serialization.JsonOps;
import io.redspace.ironsjewelry.core.data.AttributeInstance;
import io.redspace.ironsjewelry.core.data.MaterialDefinition;
import io.redspace.ironsjewelry.registry.ParameterTypeRegistry;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class JewelryMaterials implements DataProvider {
    private final PackOutput.PathProvider materials;
    private final PackOutput.PathProvider tags;
    private final CompletableFuture<HolderLookup.Provider> lookup;

    public JewelryMaterials(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        materials = output.createPathProvider(PackOutput.Target.DATA_PACK, "irons_jewelry/material");
        tags = output.createPathProvider(PackOutput.Target.DATA_PACK, "tags/irons_jewelry/material");
        this.lookup = lookup;
    }

    @Override
    public @NotNull CompletableFuture<?> run(@NotNull CachedOutput output) {
        return lookup.thenCompose(registries -> {
            var runeId = ItemRegistry.GUNWEAVING_RUNE.getId();
            // Spellbooks の系統ルーンと同じ基礎量にし、品質による補正は Jewelry に任せる。
            var material = new MaterialDefinition(
                    "material.gunweaversarmament.gunweaving_rune",
                    Ingredient.of(ItemRegistry.GUNWEAVING_RUNE.get()),
                    ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "palettes/gunweaving_rune"),
                    Map.of(ParameterTypeRegistry.ATTRIBUTE_PARAMETER.get(), new AttributeInstance(
                            AttributeRegistry.GUNWEAVING_SPELL_POWER, 0.025, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)),
                    1.5);
            var materialJson = MaterialDefinition.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, registries), material)
                    .getOrThrow();
            var runeTag = new TagFile(List.of(TagEntry.element(runeId)), false, List.of());
            var tagJson = TagFile.CODEC.encodeStart(JsonOps.INSTANCE, runeTag).getOrThrow();
            return CompletableFuture.allOf(
                    DataProvider.saveStable(output, materialJson, materials.json(runeId)),
                    DataProvider.saveStable(output, tagJson, tags.json(
                            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "rune"))));
        });
    }

    @Override
    public @NotNull String getName() {
        return "Gunweaving Jewelry materials";
    }
}
