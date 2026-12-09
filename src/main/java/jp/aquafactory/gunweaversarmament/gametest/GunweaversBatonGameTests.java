package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.registry.IronsArtificeAttributes;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.item.UpgradeData;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.gui.arcane_anvil.ArcaneAnvilMenu;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

import static io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MANA_REGEN;
import static io.redspace.ironsspellbooks.api.registry.SpellRegistry.FIREBALL_SPELL;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class GunweaversBatonGameTests {
    private GunweaversBatonGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void batonImbuesAndAppliesOrbOnlyInOffhand(GameTestHelper helper) {
        var menu = new ArcaneAnvilMenu(0, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(),
                ContainerLevelAccess.NULL);
        var baton = ItemRegistry.GUNWEAVERS_BATON.toStack();
        helper.assertTrue(ISpellContainer.getOrCreate(baton).isEmpty(), "New baton must have no selected spell of its own");
        menu.getSlot(0).set(baton);
        var imbued = imbue(menu);
        helper.assertTrue(ISpellContainer.getOrCreate(imbued).getSpellAtIndex(0).getSpell() == FIREBALL_SPELL.get(),
                "Arcane Anvil must imbue the baton with Fireball");

        menu.getSlot(0).set(imbued);
        menu.getSlot(1).set(ItemRegistry.GUNWEAVING_UPGRADE_ORB.toStack());
        var upgraded = menu.getSlot(2).getItem();
        helper.assertTrue(upgraded.is(ItemRegistry.GUNWEAVERS_BATON.get())
                        && EquipmentSlot.OFFHAND.getName().equals(UpgradeData.getUpgradeData(upgraded).getUpgradedSlot()),
                "Arcane Anvil must write an offhand upgrade to the baton");
        assertOffhandModifier(helper, imbued, AttributeRegistry.GUNWEAVING_SPELL_POWER, ADD_MULTIPLIED_BASE, 0.10);
        assertOffhandModifier(helper, upgraded, AttributeRegistry.GUNWEAVING_SPELL_POWER, ADD_MULTIPLIED_BASE, 0.15);
        assertOffhandModifier(helper, upgraded, MANA_REGEN, ADD_MULTIPLIED_BASE, 0.25);
        assertOffhandModifier(helper, upgraded, IronsArtificeAttributes.CAMERA_RECOIL, ADD_MULTIPLIED_TOTAL, -0.20);
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void batonConsumesCastAndCancelButKeepsArtificeRestrictionForOtherItems(GameTestHelper helper) {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "baton-cast-test"));
        try {
            var data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            var baton = ItemRegistry.GUNWEAVERS_BATON.toStack();
            player.setItemInHand(InteractionHand.MAIN_HAND, baton);
            helper.assertTrue(CommonHooks.onItemRightClick(player, InteractionHand.MAIN_HAND) == null,
                    "Empty baton with no selected spell must yield the input");
            var container = ISpellContainer.getOrCreate(baton).mutableCopy();
            container.addSpellAtIndex(FIREBALL_SPELL.get(), 1, 0, false);
            ISpellContainer.set(baton, container.toImmutable());
            data.setMana(0);
            helper.assertTrue(CommonHooks.onItemRightClick(player, InteractionHand.MAIN_HAND) == InteractionResult.CONSUME
                            && !data.isCasting() && data.getMana() == 0,
                    "Mana rejection must consume main-hand input without starting a spell");

            player.setItemInHand(InteractionHand.MAIN_HAND, IronsArtificeItems.MUSKET.toStack());
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            helper.assertTrue(CommonHooks.onItemRightClick(player, InteractionHand.OFF_HAND) == InteractionResult.FAIL,
                    "Artifice must still block other offhand items with a two-handed gun");

            player.setItemInHand(InteractionHand.OFF_HAND, baton);
            data.setMana(100);
            helper.assertTrue(CommonHooks.onItemRightClick(player, InteractionHand.OFF_HAND) == InteractionResult.CONSUME
                            && data.isCasting() && SpellSelectionManager.OFFHAND.equals(data.getCastingEquipmentSlot())
                            && data.getPlayerCastingItem() == baton,
                    "Baton must initiate its selected spell from the offhand with a two-handed gun");
            helper.assertTrue(CommonHooks.onItemRightClick(player, InteractionHand.OFF_HAND) == InteractionResult.CONSUME
                            && !data.isCasting(),
                    "Reusing the same baton must cancel the ongoing cast and consume input");
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void batonDoesNotStartCastingWhileEitherTypeOfGunReloads(GameTestHelper helper) {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "baton-reload-test"));
        try {
            var data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            data.setMana(100);
            var baton = ItemRegistry.GUNWEAVERS_BATON.toStack();
            ISpellContainer.createImbuedContainer(FIREBALL_SPELL.get(), 1, baton);
            player.setItemInHand(InteractionHand.OFF_HAND, baton);
            for (var gun : List.of(IronsArtificeItems.MUSKET.toStack(), IronsArtificeItems.SIX_SHOOTER.toStack())) {
                ReloadState.start(gun, 40, 1, 1, null);
                player.setItemInHand(InteractionHand.MAIN_HAND, gun);
                helper.assertTrue(CommonHooks.onItemRightClick(player, InteractionHand.OFF_HAND) == InteractionResult.CONSUME
                                && !data.isCasting() && data.getMana() == 100,
                        "Reloading " + gun + " must consume baton input without starting a spell or charging mana");
            }
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    private static ItemStack imbue(ArcaneAnvilMenu menu) {
        var scroll = new ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.SCROLL.get());
        ISpellContainer.createScrollContainer(FIREBALL_SPELL.get(), 1, scroll);
        menu.getSlot(1).set(scroll);
        return menu.getSlot(2).getItem();
    }

    private static void assertOffhandModifier(GameTestHelper helper, ItemStack stack, Holder<Attribute> attribute,
                                              AttributeModifier.Operation operation, double amount) {
        stack.forEachModifier(EquipmentSlot.MAINHAND, (found, modifier) ->
                helper.assertTrue(!found.equals(attribute), "Unexpected main-hand modifier: " + modifier));
        double[] actual = {0};
        stack.forEachModifier(EquipmentSlot.OFFHAND, (found, modifier) -> {
            if (found.equals(attribute) && modifier.operation() == operation) {
                actual[0] += modifier.amount();
            }
        });
        helper.assertTrue(Math.abs(actual[0] - amount) < 1e-9,
                "Expected offhand " + attribute + " " + amount + ", got " + actual[0]);
    }
}
