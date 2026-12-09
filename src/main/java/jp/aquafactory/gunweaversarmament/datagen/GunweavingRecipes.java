package jp.aquafactory.gunweaversarmament.datagen;

import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.util.ModTags;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SchoolTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

import static io.redspace.ironsspellbooks.registries.ItemRegistry.ARCANE_ESSENCE;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.BLANK_RUNE;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.DIAMOND_SPELL_BOOK;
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

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ItemRegistry.GUNWEAVERS_BATON.get())
                .pattern(" GA")
                .pattern(" PF")
                .pattern("R  ")
                .define('A', Items.AMETHYST_SHARD)
                .define('F', ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get())
                .define('R', ItemRegistry.GUNWEAVING_RUNE.get())
                .define('G', Items.GOLD_INGOT)
                .define('P', ItemTags.PLANKS)
                .unlockedBy("has_gunweaving_rune", has(ItemRegistry.GUNWEAVING_RUNE.get()))
                .save(output);

        gunweavingManual(output, ItemRegistry.MARSHALS_SPELL_MANUAL, IronsArtificeItems.BULLET_BOX.get());
        gunweavingManual(output, ItemRegistry.GUNWEAVERS_FIELD_MANUAL, IronsArtificeItems.COWBOY_HAT.get());

        spellMarshalArmor(output, ItemRegistry.SPELL_MARSHAL_ARMOR_HAT, ModTags.BASE_WIZARD_HELMET,
                IronsArtificeItems.COWBOY_HAT.get());
        spellMarshalArmor(output, ItemRegistry.SPELL_MARSHAL_TRICORNE_HAT, ModTags.BASE_WIZARD_HELMET,
                IronsArtificeItems.TRICORNE_HAT.get());
        spellMarshalArmor(output, ItemRegistry.SPELL_MARSHAL_ARMOR_COAT, ModTags.BASE_WIZARD_CHESTPLATE, ARCANE_ESSENCE.get());
        spellMarshalArmor(output, ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS, ModTags.BASE_WIZARD_LEGGINGS, ARCANE_ESSENCE.get());
        spellMarshalArmor(output, ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS, ModTags.BASE_WIZARD_BOOTS, ARCANE_ESSENCE.get());
    }

    private void gunweavingManual(RecipeOutput output, DeferredItem<? extends Item> manual, Item addition) {
        var rune = Ingredient.of(ItemRegistry.GUNWEAVING_RUNE.get());
        var base = Ingredient.of(DIAMOND_SPELL_BOOK.get());
        output.accept(manual.getId(),
                new SmithingTransformRecipe(rune, base, Ingredient.of(addition), new ItemStack(manual.get())), null);
    }

    private void spellMarshalArmor(RecipeOutput output, DeferredItem<? extends Item> armor, TagKey<Item> wizardArmor,
                                   Item addition) {
        var result = armor.get().getDefaultInstance();
        var rune = ItemRegistry.GUNWEAVING_RUNE.get();
        var base = Ingredient.of(wizardArmor);
        output.accept(armor.getId().withSuffix("_smithing"),
                new SmithingTransformRecipe(Ingredient.of(rune), base, Ingredient.of(addition), result), null);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, result)
                .requires(base)
                .requires(rune)
                .requires(addition)
                .unlockedBy("has_wizard_armor", has(wizardArmor))
                .save(output, armor.getId().withSuffix("_crafting"));
    }
}
