package jp.aquafactory.gunweaversarmament.datagen;

import io.redspace.irons_artifice.registry.IronsArtificeItems;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SchoolTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

import static io.redspace.ironsspellbooks.registries.ItemRegistry.ARCANE_ESSENCE;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.BLANK_RUNE;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.UPGRADE_ORB;

public final class GunweavingRecipes extends RecipeProvider {
    public GunweavingRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup);
    }

    @Override
    protected void buildRecipes(@NotNull RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get(), 8)
                .pattern("BBB")
                .pattern("BEB")
                .pattern("BBB")
                .define('B', IronsArtificeItems.BULLET.get())
                .define('E', ARCANE_ESSENCE.get())
                .unlockedBy("has_bullet", has(IronsArtificeItems.BULLET.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegistry.GUNWEAVING_RUNE.get())
                .pattern("FFF")
                .pattern("FRF")
                .pattern("FFF")
                .define('F', SchoolTags.GUNWEAVING_FOCUS)
                .define('R', BLANK_RUNE.get())
                .unlockedBy("has_blank_rune", has(BLANK_RUNE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegistry.GUNWEAVING_UPGRADE_ORB.get())
                .pattern("RRR")
                .pattern("ROR")
                .pattern("RRR")
                .define('R', ItemRegistry.GUNWEAVING_RUNE.get())
                .define('O', UPGRADE_ORB.get())
                .unlockedBy("has_upgrade_orb", has(UPGRADE_ORB.get()))
                .save(output);
    }
}
