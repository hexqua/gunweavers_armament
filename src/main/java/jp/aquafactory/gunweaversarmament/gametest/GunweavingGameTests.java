package jp.aquafactory.gunweaversarmament.gametest;

import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsjewelry.core.data.AttributeInstance;
import io.redspace.ironsjewelry.registry.IronsJewelryRegistries;
import io.redspace.ironsjewelry.registry.ParameterTypeRegistry;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.gui.arcane_anvil.ArcaneAnvilMenu;
import io.redspace.ironsspellbooks.util.ModTags;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.MagicRegistry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;

import static io.redspace.ironsspellbooks.registries.ItemRegistry.ARCANE_ESSENCE;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.BLANK_RUNE;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.UPGRADE_ORB;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class GunweavingGameTests {
    private GunweavingGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void craftedReagentResolvesGunweavingFocus(GameTestHelper helper) {
        var bullet = IronsArtificeItems.BULLET.get();
        var reagent = craft(helper, ARCANE_ESSENCE.get(), bullet);
        var school = GunweavingSchoolRegistry.GUNWEAVING.get();
        helper.assertTrue(reagent.is(ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get()) && reagent.getCount() == 8,
                "Crafting with Artifice bullets must produce eight reagents");
        helper.assertTrue(reagent.is(ModTags.SCHOOL_FOCUS) && SchoolRegistry.getSchoolsFromFocus(reagent).contains(school),
                "The reagent must be accepted as a Gunweaving scroll forge focus");
        helper.assertTrue(!school.isFocus(new ItemStack(bullet)), "Ordinary Artifice bullets must not be a Gunweaving focus");
        var damage = helper.getLevel().registryAccess().holderOrThrow(school.getDamageType());
        helper.assertTrue(damage.is(MagicRegistry.GUNWEAVING_MAGIC) && damage.is(Tags.DamageTypes.IS_MAGIC),
                "Gunweaving must resolve its damage type as magic damage");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void craftedOrbIncreasesPowerThroughArcaneAnvil(GameTestHelper helper) {
        var rune = craft(helper, BLANK_RUNE.get(), ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get());
        helper.assertTrue(rune.is(ItemRegistry.GUNWEAVING_RUNE.get()) && rune.is(ModTags.INSCRIBED_RUNES),
                "The reagent must craft an inscribed Gunweaving rune");
        var orb = craft(helper, UPGRADE_ORB.get(), rune.getItem());
        helper.assertTrue(orb.is(ItemRegistry.GUNWEAVING_UPGRADE_ORB.get()),
                "Gunweaving runes must craft the Gunweaving upgrade orb");

        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var school = GunweavingSchoolRegistry.GUNWEAVING.get();
        helper.assertTrue(school.getPowerFor(player) == 1 && school.getResistanceFor(player) == 1,
                "Gunweaving power and resistance must both default to one");
        var menu = new ArcaneAnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
        menu.getSlot(0).set(new ItemStack(Items.IRON_CHESTPLATE));
        menu.getSlot(1).set(orb);
        menu.createResult();
        var upgradedArmor = menu.getSlot(2).getItem().copy();
        helper.assertTrue(upgradedArmor.is(Items.IRON_CHESTPLATE), "The Arcane Anvil must accept the crafted orb");
        player.setItemSlot(EquipmentSlot.CHEST, upgradedArmor);
        player.tick();
        helper.assertTrue(Math.abs(school.getPowerFor(player) - 1.05) < 0.000001,
                "The equipped armor must grant five percent Gunweaving spell power");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void jewelryAcceptsRuneWhenLoaded(GameTestHelper helper) {
        if (ModList.get().isLoaded("irons_jewelry")) {
            JewelryScenario.verify(helper);
        }
        helper.succeed();
    }

    private static ItemStack craft(GameTestHelper helper, Item center, Item surrounding) {
        var grid = new ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++) {
            grid.add(new ItemStack(i == 4 ? center : surrounding));
        }
        var input = CraftingInput.of(3, 3, grid);
        var level = helper.getLevel();
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        return recipe.value().assemble(input, level.registryAccess());
    }

    // Jewelry の型を参照するテスト処理は、標準構成でテストを探索できるよう分離する。
    private static final class JewelryScenario {
        private static void verify(GameTestHelper helper) {
            var access = helper.getLevel().registryAccess();
            var material = IronsJewelryRegistries.materialRegistry(access)
                    .getHolderOrThrow(ResourceKey.create(IronsJewelryRegistries.Keys.MATERIAL_REGISTRY_KEY,
                            ItemRegistry.GUNWEAVING_RUNE.getId()));
            var inscription = IronsJewelryRegistries.partRegistry(access)
                    .get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "rune_inscription"));
            helper.assertTrue(inscription != null && inscription.canUseMaterial(material),
                    "Spellbooks rune inscription must accept the Gunweaving material");
            var ingredient = material.value().ingredient().orElseThrow();
            helper.assertTrue(ingredient.test(new ItemStack(ItemRegistry.GUNWEAVING_RUNE.get())),
                    "Jewelry must use the crafted Gunweaving rune");
            var bonus = (AttributeInstance) material.value().bonusParameters()
                    .get(ParameterTypeRegistry.ATTRIBUTE_PARAMETER.get());
            helper.assertTrue(bonus != null && bonus.attribute().equals(AttributeRegistry.GUNWEAVING_SPELL_POWER)
                            && bonus.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,
                    "Jewelry must resolve the Gunweaving spell power bonus");
        }
    }
}
