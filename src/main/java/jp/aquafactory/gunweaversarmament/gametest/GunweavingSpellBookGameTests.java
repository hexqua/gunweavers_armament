package jp.aquafactory.gunweaversarmament.gametest;

import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.compat.Curios;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

import java.util.List;

import static io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.DIAMOND_SPELL_BOOK;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class GunweavingSpellBookGameTests {
    private GunweavingSpellBookGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void spellBooksExposeSlotsAndCurioAttributes(GameTestHelper helper) {
        var slot = new SlotContext(Curios.SPELLBOOK_SLOT, null, 0, false, true);
        var spellBookTag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curios", slot.identifier()));
        for (var book : List.of(ItemRegistry.GUNWEAVERS_FIELD_MANUAL, ItemRegistry.MARSHALS_SPELL_MANUAL)) {
            var stack = new ItemStack(book.get());
            var container = ISpellContainer.get(stack);
            helper.assertTrue(container != null && container.isEmpty() && container.getMaxSpellCount() == 10,
                    book.getId() + " must initialize an empty 10-slot spell container");
            helper.assertTrue(stack.is(spellBookTag), book.getId() + " must be accepted by the spellbook slot tag");

            var modifiers = CuriosApi.getAttributeModifiers(slot, book.getId(), stack);
            var mana = modifiers.get(MAX_MANA);
            var power = modifiers.get(AttributeRegistry.GUNWEAVING_SPELL_POWER);
            helper.assertTrue(mana.size() == 1 && mana.stream().anyMatch(modifier ->
                            modifier.operation() == AttributeModifier.Operation.ADD_VALUE && modifier.amount() == 200),
                    book.getId() + " must add 200 max mana, got " + mana);
            helper.assertTrue(power.size() == 1 && power.stream().anyMatch(modifier ->
                            modifier.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_BASE && modifier.amount() == 0.1),
                    book.getId() + " must multiply base Gunweaving spell power by an additional 0.1, got " + power);
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void smithingManualsPreservesInscribedSpellsAndExtraSlots(GameTestHelper helper) {
        assertSmithingCarryover(helper, IronsArtificeItems.BULLET_BOX.get(), ItemRegistry.MARSHALS_SPELL_MANUAL.get());
        assertSmithingCarryover(helper, IronsArtificeItems.COWBOY_HAT.get(), ItemRegistry.GUNWEAVERS_FIELD_MANUAL.get());
        helper.succeed();
    }

    private static void assertSmithingCarryover(GameTestHelper helper, Item addition, Item expected) {
        var level = helper.getLevel();
        var base = new ItemStack(DIAMOND_SPELL_BOOK.get());
        var spells = ISpellContainer.create(11, true, true).mutableCopy();
        spells.addSpellAtIndex(SpellRegistry.FIREBALL_SPELL.get(), 2, 10, false);
        ISpellContainer.set(base, spells.toImmutable());

        var input = new SmithingRecipeInput(ItemRegistry.GUNWEAVING_RUNE.toStack(), base, new ItemStack(addition));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level)
                .orElseThrow(() -> new IllegalStateException("Missing smithing recipe for " + expected));
        var result = recipe.value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(expected), "Expected smithing result " + expected + ", got " + result);
        var resultSpells = ISpellContainer.getOrCreate(result);
        helper.assertTrue(resultSpells.getMaxSpellCount() == 11,
                expected + " must preserve 11 slots, got " + resultSpells.getMaxSpellCount());
        var activeSpells = resultSpells.getActiveSpells();
        helper.assertTrue(activeSpells.size() == 1 && activeSpells.equals(spells.getActiveSpells()),
                expected + " must preserve level 2 Fireball in the extra slot, got " + activeSpells);
    }
}
