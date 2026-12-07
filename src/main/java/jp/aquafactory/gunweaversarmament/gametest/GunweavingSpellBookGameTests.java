package jp.aquafactory.gunweaversarmament.gametest;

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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

import java.util.List;

import static io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA;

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
}
