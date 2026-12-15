package jp.aquafactory.gunweaversarmament.gametest;

import com.heavyartillery.weapon.trait.ReserveAmmo;
import com.ironsspellbullet.component.ModDataComponents;
import com.ironsspellbullet.component.SpellChamberData;
import com.ironsspellbullet.event.ActiveSpellBulletManager;
import com.ironsspellbullet.event.ReloadHelper;
import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.events.ServerEvents;
import io.redspace.irons_artifice.item.BulletContainerItem;
import io.redspace.irons_artifice.item.BulletContainerItem;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.network.packets.ServerboundReloadGunPacket;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.util.Utils;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.compat.AssortieReserveAmmo;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualAmmo;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
public final class MarshalManualGameTests {
    private static final String ASSORTIE = "artificesassortie";
    private static final String HEAVY = "artifice_heavy_artillery";
    private static final String QS = "qs_arms_addon";

    private MarshalManualGameTests() {
    }

    @GameTest(template = "gametest/basic_floor", timeoutTicks = 420)
    public static void marshalManualGeneratesOnlyAtEquippedIntervals(GameTestHelper helper) {
        var player = player(helper);
        var manual = ItemRegistry.MARSHALS_SPELL_MANUAL.toStack();
        var data = MagicData.getPlayerMagicData(player);
        data.setServerPlayer(player);
        Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
        data.setMana(15);
        player.setItemInHand(InteractionHand.MAIN_HAND, manual);
        tickGeneration(player);
        at(helper, player, 5, () -> {
            helper.assertTrue(MarshalManualAmmo.available(manual) == 0
                    && !MarshalManualAmmo.stored(manual).prioritizeManual(), "A new held book must be empty and prefer inventory");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Utils.setPlayerSpellbookStack(player, manual);
            tickGeneration(player);
        });
        at(helper, player, 104, () -> {
            tickGeneration(player);
            helper.assertTrue(MarshalManualAmmo.available(manual) == 0 && data.getMana() == 15,
                    "Equipping the manual must begin a new 100-tick interval, got "
                            + MarshalManualAmmo.available(manual) + " rounds and " + data.getMana() + " mana at tick 99");
        });
        at(helper, player, 105, () -> {
            tickGeneration(player);
            helper.assertTrue(MarshalManualAmmo.available(manual) == 1 && data.getMana() == 0,
                    "The first interval must charge exactly 15 mana for one round");
        });
        at(helper, player, 205, () -> {
            tickGeneration(player);
            helper.assertTrue(MarshalManualAmmo.available(manual) == 1 && data.getMana() == 0,
                    "An unaffordable generation attempt must skip the interval");
            seed(manual, 5, true);
            data.setMana(30);
        });
        at(helper, player, 305, () -> {
            tickGeneration(player);
            helper.assertTrue(MarshalManualAmmo.available(manual) == 6 && data.getMana() == 15,
                    "Generation must stop at the sixth round");
        });
        at(helper, player, 405, () -> {
            tickGeneration(player);
            helper.assertTrue(MarshalManualAmmo.available(manual) == 6 && data.getMana() == 15,
                    "A full manual must not spend mana");
            var saved = (CompoundTag) manual.save(helper.getLevel().registryAccess());
            var restored = ItemStack.parseOptional(helper.getLevel().registryAccess(), saved);
            helper.assertTrue(MarshalManualAmmo.stored(restored).equals(new MarshalManualAmmo.Ammo(6, true)),
                    "Saved ammunition and priority must round-trip");
            player.discard();
            helper.succeed();
        });
        helper.runAfterDelay(419, player::discard);
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualRespectsReloadPriority(GameTestHelper helper) {
        withPlayer(helper, player -> verifyReloadPriority(helper, player));
        helper.succeed();
    }

    private static void verifyReloadPriority(GameTestHelper helper, FakePlayer player) {
        var gun = emptyGun(IronsArtificeItems.CLOCKWORK_RIFLE.toStack());
        var manual = equip(player, 4, false);
        var box = IronsArtificeItems.BULLET_BOX.toStack();
        player.getInventory().setItem(9, box);
        BulletContainerItem.storeInPouches(player.getInventory(), IronsArtificeItems.BULLET.toStack(1));
        player.getInventory().setItem(10, IronsArtificeItems.BULLET.toStack(1));
        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(((GunItem) gun.getItem()).magazineCapacity() - 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        start(player);
        finish(helper, player, gun);
        helper.assertTrue(GunplayManager.countBullets(player) == 0 && MarshalManualAmmo.available(manual) == 3,
                "Inventory and AmmoBox rounds must be consumed before the manual");

        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(((GunItem) gun.getItem()).magazineCapacity() - 3));
        Utils.setPlayerSpellbookStack(player, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, manual);
        player.setShiftKeyDown(true);
        manual.use(player.level(), player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        helper.assertTrue(MarshalManualAmmo.stored(manual).prioritizeManual(),
                "Using the manual while sneaking must switch to manual priority");
        seed(manual, 2, true);
        Utils.setPlayerSpellbookStack(player, manual);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        player.getInventory().setItem(10, IronsArtificeItems.BULLET.toStack(2));
        start(player);
        finish(helper, player, gun);
        helper.assertTrue(GunplayManager.countBullets(player) == 1 && MarshalManualAmmo.available(manual) == 0,
                "Manual priority must consume two book rounds and draw only the shortfall from inventory");
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualOnlySuppliesCompletedHandReloads(GameTestHelper helper) {
        withPlayer(helper, player -> verifyCompletedHandReloads(helper, player));
        helper.succeed();
    }

    private static void verifyCompletedHandReloads(GameTestHelper helper, FakePlayer player) {
        var gun = emptyGun(IronsArtificeItems.CLOCKWORK_RIFLE.toStack());
        var manual = equip(player, 3, true);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        GunplayManager.attemptStartReload(player, gun);
        helper.assertTrue(!GunItem.isReloading(gun), "A reload without manual input must not count the manual");
        start(player);
        helper.assertTrue(GunItem.isReloading(gun), "A manual reload must start with book ammunition alone");
        ReloadState.remove(gun);
        GunplayManager.attemptFinishReload(player, gun, 0);
        helper.assertTrue(MarshalManualAmmo.available(manual) == 3 && GunItem.getMagazine(gun).isEmpty(),
                "A direct completion after cancellation must not load book ammunition");

        start(player);
        Utils.setPlayerSpellbookStack(player, ItemStack.EMPTY);
        finish(helper, player, gun);
        helper.assertTrue(MarshalManualAmmo.available(manual) == 3 && GunItem.getMagazine(gun).isEmpty(),
                "A book removed before completion must keep its rounds");

        Utils.setPlayerSpellbookStack(player, manual);
        player.getAbilities().instabuild = true;
        start(player);
        finish(helper, player, gun);
        helper.assertTrue(MarshalManualAmmo.available(manual) == 3 && !GunItem.getMagazine(gun).isEmpty(),
                "Creative mode must reload without spending book ammunition");
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualSuppliesAssortieReserve(GameTestHelper helper) {
        if (ModList.get().isLoaded(ASSORTIE)) {
            withPlayer(helper, player -> {
                var manual = equip(player, 3, false);
                var gun = addonItem(ASSORTIE, "echowork_long_gun");
                var modifier = addonItem(ASSORTIE, "enchanted_magazine_modifier");
                new GunContainer(gun).setItem(0, modifier);
                int capacity = ((GunItem) gun.getItem()).magazineCapacity();
                GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(capacity));
                player.setItemInHand(InteractionHand.MAIN_HAND, gun);
                start(player);
                helper.assertTrue(!GunItem.isReloading(gun) && AssortieReserveAmmo.count(player, gun) == 0,
                        "A full main magazine must not start a reserve-only reload");
                GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(capacity - 1));
                player.getInventory().setItem(9, IronsArtificeItems.BULLET.toStack(1));
                start(player);
                finish(helper, player, gun);
                long reserve = AssortieReserveAmmo.count(player, gun);
                helper.assertTrue(reserve == 1 && GunItem.getMagazine(gun).count() == capacity
                                && GunplayManager.countBullets(player) == 0 && MarshalManualAmmo.available(manual) == 2,
                        "Assortie must fill reserve rounds from the manual after the physical round fills the magazine");
            });
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualHudCountsOnlyEligibleRounds(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var manual = equip(player, 3, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, IronsArtificeItems.MUSKET.toStack());
            var hud = hudAmmo(player);
            helper.assertTrue(hud.displayedRounds() == 3 && hud.physicalRounds() == 0 && hud.bookRounds() == 3,
                    "A manual alone must provide three normal HUD rounds and no physical rounds");

            player.getInventory().setItem(9, IronsArtificeItems.BULLET.toStack(1));
            hud = hudAmmo(player);
            helper.assertTrue(hud.displayedRounds() == 4 && hud.physicalRounds() == 1 && hud.bookRounds() == 3,
                    "The normal HUD must add the manual rounds exactly once");

            if (ModList.get().isLoaded("irons_spell_bullet")) {
                SpellbulletTests.verifySpecialHud(helper, player);
            }
            helper.assertTrue(MarshalManualAmmo.available(manual) == 3,
                    "Reading the ammo HUD must not consume manual rounds");
        });
        helper.succeed();
    }

    private static MarshalManualReload.HudAmmo hudAmmo(FakePlayer player) {
        return MarshalManualReload.countForHud(player, () -> GunplayManager.countBullets(player));
    }

    private static final class HeavyArtilleryTests {
        private static void verifyCongreveHud(GameTestHelper helper, FakePlayer player, ItemStack gun, int physical,
                                              int expected) {
            // Heavy Artillery の HUD は countBullets の戻り値を装填可能数に換算する。
            var hud = MarshalManualReload.countForHud(player,
                    () -> ReserveAmmo.effectiveAvailable(GunplayManager.countBullets(player), ReserveAmmo.cost(player, gun)));
            helper.assertTrue(hud.displayedRounds() == expected && hud.physicalRounds() == physical && hud.bookRounds() == 6,
                    "Expected " + expected + " Congreve HUD rounds with six book rounds and " + physical
                            + " physical rounds, got " + hud);
        }
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualLoadsAndReturnsNormalSpellbulletRounds(GameTestHelper helper) {
        if (ModList.get().isLoaded("irons_spell_bullet")) {
            withPlayer(helper, player -> SpellbulletTests.reloadAndUnloadManualRound(helper, player));
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualDoesNotSupplySpellbulletSpecialReload(GameTestHelper helper) {
        if (ModList.get().isLoaded(ASSORTIE) && ModList.get().isLoaded("irons_spell_bullet")) {
            withPlayer(helper, player -> SpellbulletTests.reloadSpecialRound(helper, player));
        }
        helper.succeed();
    }

    private static final class SpellbulletTests {
        private static void verifyHeavyChamber(GameTestHelper helper, ItemStack gun) {
            var chamber = gun.getOrDefault(ModDataComponents.LOADED_SPELLS.get(), SpellChamberData.EMPTY);
            helper.assertTrue(chamber.count() == 1 && chamber.peekNext().equals(SpellChamberData.SpellSlotEntry.EMPTY),
                    "The Congreve chamber must record one normal slot regardless of the reserve cost");
        }

        private static void payHeavyCostFromBulletBox(GameTestHelper helper, FakePlayer player) {
            var gun = emptyGun(addonItem(HEAVY, "gunsteel_congreve"));
            var manual = equip(player, 6, false);
            var box = IronsArtificeItems.BULLET_BOX.toStack();
            var special = ReloadHelper.createSpellBullet(SpellRegistry.FIREBALL_SPELL.get(), 1, 1);
            player.getInventory().setItem(9, box);
            int specialStored = BulletContainerItem.storeInPouches(player.getInventory(), special.copy());
            int normalStored = BulletContainerItem.storeInPouches(player.getInventory(), IronsArtificeItems.BULLET.toStack(7));
            helper.assertTrue(specialStored == 1 && normalStored == 7,
                    "The bullet box must contain one Fireball round and seven normal rounds before reloading");
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);

            var playerId = player.getUUID();
            ActiveSpellBulletManager.setSelectedSpell(playerId, ActiveSpellBulletManager.NORMAL_BULLET);
            try {
                start(player);
                finish(helper, player, gun);
                var remaining = BulletContainerItem.contents(box).stacks();
                helper.assertTrue(GunItem.getMagazine(gun).count() == 1 && MarshalManualAmmo.available(manual) == 5
                                && remaining.size() == 1 && ItemStack.matches(remaining.getFirst(), special),
                        "The Congreve must spend seven normal rounds from the box, then one book round, and preserve Fireball");
                verifyHeavyChamber(helper, gun);
            } finally {
                ActiveSpellBulletManager.clear(playerId);
            }
        }

        private static void verifySpecialHud(GameTestHelper helper, FakePlayer player) {
            var spell = SpellRegistry.FIREBALL_SPELL.get();
            player.getInventory().setItem(10, ReloadHelper.createSpellBullet(spell, 1, 1));
            var playerId = player.getUUID();
            ActiveSpellBulletManager.setSelectedSpell(playerId, spell.getSpellResource().toString());
            try {
                var hud = hudAmmo(player);
                helper.assertTrue(hud.displayedRounds() == 1 && hud.physicalRounds() < 0,
                        "The Fireball HUD must keep its special count without applying the manual tint");
            } finally {
                ActiveSpellBulletManager.clear(playerId);
            }
        }

        private static void reloadAndUnloadManualRound(GameTestHelper helper, FakePlayer player) {
            var manual = equip(player, 3, false);
            var gun = emptyGun(IronsArtificeItems.MUSKET.toStack());
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);

            var playerId = player.getUUID();
            ActiveSpellBulletManager.setSelectedSpell(playerId, ActiveSpellBulletManager.NORMAL_BULLET);
            try {
                start(player);
                finish(helper, player, gun);
                var chamber = gun.getOrDefault(ModDataComponents.LOADED_SPELLS.get(), SpellChamberData.EMPTY);
                helper.assertTrue(GunItem.getMagazine(gun).count() == 1 && chamber.count() == 1
                                && !chamber.peekNext().hasSpell() && MarshalManualAmmo.available(manual) == 2,
                        "An empty musket must load one normal round from the equipped manual");

                var spell = SpellRegistry.FIREBALL_SPELL.get();
                var spellId = spell.getSpellResource().toString();
                player.getInventory().setItem(10, ReloadHelper.createSpellBullet(spell, 1, 1));
                ActiveSpellBulletManager.setSelectedSpell(playerId, spellId);
                start(player);
                finish(helper, player, gun);

                chamber = gun.getOrDefault(ModDataComponents.LOADED_SPELLS.get(), SpellChamberData.EMPTY);
                helper.assertTrue(GunItem.getMagazine(gun).count() == 1 && chamber.count() == 1
                                && spellId.equals(chamber.peekNext().spellId()) && player.getInventory().getItem(10).isEmpty(),
                        "Switching the musket to Fireball must load the supplied special round");
                helper.assertTrue(ReloadHelper.countSpecificBullets(player, ActiveSpellBulletManager.NORMAL_BULLET) == 1
                                && MarshalManualAmmo.available(manual) == 2,
                        "Switching to Fireball must return the manual round as one normal item without spending the manual");
            } finally {
                ActiveSpellBulletManager.clear(playerId);
            }
        }

        private static void reloadSpecialRound(GameTestHelper helper, FakePlayer player) {
            var manual = equip(player, 3, true);
            var gun = emptyGun(addonItem(ASSORTIE, "echowork_long_gun"));
            new GunContainer(gun).setItem(0, addonItem(ASSORTIE, "enchanted_magazine_modifier"));
            player.setItemInHand(InteractionHand.MAIN_HAND, gun);
            player.getInventory().setItem(9, IronsArtificeItems.BULLET.toStack(1));
            var spell = SpellRegistry.FIREBALL_SPELL.get();
            var spellId = spell.getSpellResource().toString();
            player.getInventory().setItem(10, ReloadHelper.createSpellBullet(spell, 1, 1));

            var playerId = player.getUUID();
            ActiveSpellBulletManager.setSelectedSpell(playerId, spellId);
            try {
                start(player);
                finish(helper, player, gun);
                var chamber = gun.getOrDefault(ModDataComponents.LOADED_SPELLS.get(), SpellChamberData.EMPTY);
                helper.assertTrue(GunItem.getMagazine(gun).count() == 1 && chamber.count() == 1
                                && spellId.equals(chamber.peekNext().spellId()) && player.getInventory().getItem(10).isEmpty(),
                        "Reload must load exactly the supplied Fireball round");
                helper.assertTrue(player.getInventory().getItem(9).getCount() == 1
                                && MarshalManualAmmo.available(manual) == 3 && AssortieReserveAmmo.count(player, gun) == 0,
                        "Special reload must preserve normal rounds and leave Assortie reserves empty");
            } finally {
                ActiveSpellBulletManager.clear(playerId);
            }
        }
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualPaysHeavyArtilleryAmmoCost(GameTestHelper helper) {
        if (ModList.get().isLoaded(HEAVY)) {
            withPlayer(helper, player -> {
                var gun = emptyGun(addonItem(HEAVY, "gunsteel_congreve"));
                var manual = equip(player, 6, true);
                player.setItemInHand(InteractionHand.MAIN_HAND, gun);
                HeavyArtilleryTests.verifyCongreveHud(helper, player, gun, 0, 0);
                player.getInventory().setItem(9, IronsArtificeItems.BULLET.toStack(1));
                HeavyArtilleryTests.verifyCongreveHud(helper, player, gun, 1, 0);
                start(player);
                helper.assertTrue(!GunItem.isReloading(gun) && MarshalManualAmmo.available(manual) == 6
                                && player.getInventory().getItem(9).getCount() == 1,
                        "Seven rounds must not start the default Congreve reload or spend ammunition");
                player.getInventory().setItem(9, IronsArtificeItems.BULLET.toStack(2));
                HeavyArtilleryTests.verifyCongreveHud(helper, player, gun, 2, 1);
                start(player);
                finish(helper, player, gun);
                helper.assertTrue(GunItem.getMagazine(gun).count() == 1 && MarshalManualAmmo.available(manual) == 0
                                && GunplayManager.countBullets(player) == 0,
                        "One Congreve rocket must cost six book rounds and two physical rounds");
                if (ModList.get().isLoaded("irons_spell_bullet")) {
                    SpellbulletTests.verifyHeavyChamber(helper, gun);
                }
            });
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualChecksHeavyCostAgainAtFinish(GameTestHelper helper) {
        if (ModList.get().isLoaded(HEAVY)) {
            withPlayer(helper, player -> {
                var gun = emptyGun(addonItem(HEAVY, "gunsteel_congreve"));
                var manual = equip(player, 6, true);
                player.setItemInHand(InteractionHand.MAIN_HAND, gun);
                player.getInventory().setItem(9, IronsArtificeItems.BULLET.toStack(2));
                start(player);
                player.getInventory().getItem(9).shrink(1);
                finish(helper, player, gun);
                helper.assertTrue(GunItem.getMagazine(gun).count() == 0 && MarshalManualAmmo.available(manual) == 6
                                && player.getInventory().getItem(9).getCount() == 1,
                        "Dropping below eight rounds during reload must preserve the remaining ammunition");
                if (ModList.get().isLoaded("irons_spell_bullet")) {
                    helper.assertTrue(!gun.has(ModDataComponents.LOADED_SPELLS.get()),
                            "An unpaid Congreve reload must leave the spell chamber empty");
                }
            });
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualPaysHeavyCostFromBulletBox(GameTestHelper helper) {
        if (ModList.get().isLoaded(HEAVY) && ModList.get().isLoaded("irons_spell_bullet")) {
            withPlayer(helper, player -> SpellbulletTests.payHeavyCostFromBulletBox(helper, player));
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void marshalManualKeepsRoundsDuringQsAutomaticReloads(GameTestHelper helper) {
        if (ModList.get().isLoaded(QS)) {
            withPlayer(helper, player -> {
                var gun = emptyGun(IronsArtificeItems.CLOCKWORK_RIFLE.toStack());
                var manual = equip(player, 3, true);
                new GunContainer(gun).setItem(0, addonItem(QS, "mechanical_reloader_modifier"));
                player.setItemInHand(InteractionHand.MAIN_HAND, gun);
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
                helper.assertTrue(!GunItem.isReloading(gun), "Mechanical Reloader must not start on book rounds alone");

                player.getInventory().setItem(9, IronsArtificeItems.BULLET.toStack(2));
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
                finish(helper, player, gun);
                helper.assertTrue(GunItem.getMagazine(gun).count() == 2 && MarshalManualAmmo.available(manual) == 3
                                && GunplayManager.countBullets(player) == 0,
                        "Mechanical Reloader must consume two physical rounds and preserve the manual");

                GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(0));
                player.getInventory().setItem(9, IronsArtificeItems.BULLET.toStack(1));
                start(player);
                helper.assertTrue(GunItem.isReloading(gun), "The main-hand manual reload must be active before Showdown");
                try {
                    Class.forName("com.qs.armsaddon.gun.CowboyHatShowdownManager")
                            .getMethod("tryInstantReload", LivingEntity.class, ItemStack.class)
                            .invoke(null, player, gun);
                } catch (ReflectiveOperationException failure) {
                    throw new IllegalStateException("Could not exercise the Q's Showdown reload entry", failure);
                }
                helper.assertTrue(!GunItem.isReloading(gun) && GunItem.getMagazine(gun).count() == 1
                                && MarshalManualAmmo.available(manual) == 3 && GunplayManager.countBullets(player) == 0,
                        "The Showdown refill must use only the physical round even during a marked manual reload");
            });
        }
        helper.succeed();
    }

    private static FakePlayer player(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "marshal-manual-test"));
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        level.addNewPlayer(player);
        return player;
    }

    private static void at(GameTestHelper helper, FakePlayer player, int tick, Runnable action) {
        helper.runAfterDelay(tick, () -> {
            try {
                action.run();
            } catch (RuntimeException | Error failure) {
                player.discard();
                throw failure;
            }
        });
    }

    private static void withPlayer(GameTestHelper helper, Consumer<FakePlayer> action) {
        var player = player(helper);
        try {
            action.accept(player);
        } finally {
            player.discard();
        }
    }

    private static ItemStack equip(FakePlayer player, int rounds, boolean priority) {
        var book = ItemRegistry.MARSHALS_SPELL_MANUAL.toStack();
        seed(book, rounds, priority);
        Utils.setPlayerSpellbookStack(player, book);
        return book;
    }

    @SuppressWarnings("unchecked")
    private static void seed(ItemStack book, int rounds, boolean priority) {
        var component = (DataComponentType<MarshalManualAmmo.Ammo>) BuiltInRegistries.DATA_COMPONENT_TYPE
                .get(ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "marshal_manual_ammo"));
        book.set(component, new MarshalManualAmmo.Ammo(rounds, priority));
    }

    private static void start(FakePlayer player) {
        var packet = ServerboundReloadGunPacket.INSTANCE;
        ServerboundReloadGunPacket.handle(packet, new ServerPayloadContext(player.connection, packet.type().id()));
    }

    private static void finish(GameTestHelper helper, FakePlayer player, ItemStack gun) {
        var state = ReloadState.get(gun);
        helper.assertTrue(state != null, "Expected a reload to start");
        for (int i = 0; i < state.durationTicks() + 2 && GunItem.isReloading(gun); i++) {
            ServerEvents.onEntityTick(new EntityTickEvent.Post(player));
        }
        helper.assertTrue(!GunItem.isReloading(gun), "Expected the reload to finish");
    }

    private static void tickGeneration(FakePlayer player) {
        MarshalManualAmmo.generate(new PlayerTickEvent.Post(player));
    }

    private static ItemStack addonItem(String mod, String name) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(mod, name)).orElseThrow());
    }

    private static ItemStack emptyGun(ItemStack gun) {
        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(0));
        return gun;
    }
}
