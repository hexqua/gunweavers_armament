package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.api.AmmoEvent;
import io.redspace.irons_artifice.api.ComposeShotEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.PendingShot;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.util.Utils;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class LikeTurretGameTests {
    private static final String TEMPLATE = "gametest/basic_floor";
    private static final String BATCH = "like_turret";
    private static final String ASSORTIE = "artificesassortie";
    private static final int MANA = 350;

    private LikeTurretGameTests() {
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void semiAutoSpendsNormalRoundsAndSuppressesManualInput(GameTestHelper helper) {
        assertRepeatFire(helper, new ItemStack(IronsArtificeItems.SIX_SHOOTER.get()), 2);
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void fullAutoUsesItsOwnFireInterval(GameTestHelper helper) {
        assertRepeatFire(helper, new ItemStack(IronsArtificeItems.CLOCKWORK_RIFLE.get()), 3);
    }

    private static void assertRepeatFire(GameTestHelper helper, ItemStack gun, int interval) {
        try (var probe = new TurretProbe(helper, gun, false)) {
            probe.load(0);
            helper.assertTrue(!probe.start(10) && probe.data.getMana() == MANA,
                    "An empty gun must reject the cast without spending mana");
            int initialAmmoChecks = probe.ammoChecks;
            probe.load(3);
            FireDelayState.start(probe.player, gun, 1, 1.0F);
            helper.assertTrue(GunplayManager.queueEarlyShot(probe.player, probe.player.getLookAngle()),
                    "The input fixture must queue an early ordinary shot");
            helper.assertTrue(probe.start(10) && probe.data.getCastDurationRemaining() == 200
                            && PendingShot.get(probe.player).isEmpty(),
                    "Like Turret must start during fire delay and clear the pending shot");
            FireDelayState.start(probe.player, gun, 40, 1.0F);
            helper.assertTrue(GunplayManager.tryFire(probe.player, probe.player.getLookAngle()) == FireOutcome.EVENT_CANCELLED
                            && probe.ammoChecks == initialAmmoChecks && GunItem.getMagazine(gun).count() == 3
                            && probe.data.getMana() == MANA,
                    "Manual input must be rejected before fire delay or ammo checks without ending the cast");
            probe.finishAt(12, () -> {
                probe.assertShotOffsets(0L, (long) interval, 2L * interval);
                var first = probe.shots.getFirst();
                helper.assertTrue(first.mana == MANA - 14 && Math.abs(first.fireRate - 1.45) < 0.0001
                                && Math.abs(first.recoil - 0.82) < 0.0001,
                        "The first shot must follow mana consumption and apply level 10 bonuses: " + first);
                helper.assertTrue(probe.ammoChecks == initialAmmoChecks + 4
                                && GunItem.getMagazine(gun).isEmpty() && !probe.data.isCasting()
                                && PendingShot.get(probe.player).isEmpty(),
                        "Three shots and one empty attempt must end the cast without queuing an ordinary shot");
                probe.load(1);
                helper.assertTrue(GunplayManager.tryFire(probe.player, probe.player.getLookAngle()).fired(),
                        "Ordinary fire must resume after the cast");
            });
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 220)
    public static void completedChannelPaysForTerminalCastWithoutFiringAgain(GameTestHelper helper) {
        try (var probe = new TurretProbe(helper, new ItemStack(IronsArtificeItems.CLOCKWORK_RIFLE.get()), true)) {
            probe.load(1);
            Objects.requireNonNull(probe.player.getAttribute(AttributeRegistry.CAST_TIME_REDUCTION)).setBaseValue(2);
            helper.assertTrue(probe.start(1) && probe.data.getCastDurationRemaining() == 200,
                    "Cast-time attributes must not change the 200-tick channel");
            probe.finishAt(204, () -> {
                helper.assertTrue(!probe.data.isCasting() && probe.data.getMana() == MANA - 21 * 5
                                && probe.data.getPlayerCooldowns().isOnCooldown(SpellRegistry.LIKE_TURRET.get()),
                        "Natural completion must spend 21 mana installments and start cooldown");
                helper.assertTrue(probe.shots.size() == 50 && probe.shots.getLast().tick - probe.shots.getFirst().tick == 196,
                        "A four-tick gun must fire 50 times inside the channel, got " + probe.shots.size());
            });
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void lowManaEndsChannelBeforeAnotherShot(GameTestHelper helper) {
        try (var probe = new TurretProbe(helper, new ItemStack(IronsArtificeItems.CLOCKWORK_RIFLE.get()), false)) {
            probe.load(8);
            probe.data.setMana(10);
            helper.assertTrue(probe.start(1), "Two mana installments must allow the cast to start");
            probe.finishAt(13, () -> {
                probe.assertShotOffsets(0L, 4L, 8L);
                helper.assertTrue(!probe.data.isCasting() && probe.data.getMana() == 0
                                && GunItem.getMagazine(probe.gun).count() == 5,
                        "Low mana must end the cast before any further ammunition is spent");
            });
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void tripleBurstFollowUpsRejectLikeTurret(GameTestHelper helper) {
        try (var probe = new TurretProbe(helper, new ItemStack(IronsArtificeItems.CLOCKWORK_RIFLE.get()), false)) {
            probe.load(6);
            var burst = SpellRegistry.TRIPLE_BURST.get();
            helper.assertTrue(burst.attemptInitiateCast(ItemStack.EMPTY, 1, probe.player.level(),
                    probe.player, CastSource.SPELLBOOK, true, "spellbook"), "Triple Burst must start");
            probe.at(21, () -> helper.assertTrue(!probe.data.isCasting() && probe.shots.size() == 1
                            && !probe.start(1) && probe.data.getMana() == MANA - 50,
                    "Active Triple Burst follow-ups must reject Like Turret without consuming mana"));
            probe.finishAt(29, () -> {
                probe.assertShotOffsets(0L, 3L, 6L);
                helper.assertTrue(probe.start(1), "The completed burst must allow Like Turret to start");
            });
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void swappingGunEndsChannel(GameTestHelper helper) {
        assertInterrupted(helper, probe -> {
            probe.player.getInventory().setItem(1, probe.gun.copy());
            probe.player.getInventory().selected = 1;
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void startingReloadEndsChannel(GameTestHelper helper) {
        assertInterrupted(helper, probe -> ReloadState.start(probe.gun, 30, 1.0F, 1, null));
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void dyingEndsChannel(GameTestHelper helper) {
        assertInterrupted(helper, probe -> probe.player.setHealth(0.0F));
    }

    private static void assertInterrupted(GameTestHelper helper, Consumer<TurretProbe> interrupt) {
        try (var probe = new TurretProbe(helper, new ItemStack(IronsArtificeItems.CLOCKWORK_RIFLE.get()), false)) {
            probe.load(3);
            helper.assertTrue(probe.start(1), "An eligible gun must start the cast");
            probe.at(2, () -> interrupt.accept(probe));
            probe.finishAt(8, () -> helper.assertTrue(!probe.data.isCasting() && probe.shots.size() == 1
                            && GunItem.getMagazine(probe.gun).count() == 2,
                    "Interruption must stop the cast and preserve all rounds after the first shot"));
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void emptyAssortieMagazineFiresTheLastReserveRound(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ASSORTIE)) {
            helper.succeed();
            return;
        }
        var gun = new ItemStack(BuiltInRegistries.ITEM.get(assortieId("echowork_long_gun")));
        var modifier = new ItemStack(BuiltInRegistries.ITEM.get(assortieId("enchanted_magazine_modifier")));
        @SuppressWarnings("unchecked")
        var reserve = (DataComponentType<Integer>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                assortieId("enchanted_magazine_ammo"));
        modifier.set(reserve, 1);
        new GunContainer(gun).setItem(0, modifier);
        try (var probe = new TurretProbe(helper, gun, false)) {
            probe.load(0);
            helper.assertTrue(probe.start(1), "A reserve round must allow casting with an empty magazine");
            probe.finishAt(36, () -> {
                var installed = new GunContainer(gun).getItem(0);
                helper.assertTrue(!probe.data.isCasting() && probe.shots.size() == 1
                                && GunItem.getMagazine(gun).isEmpty() && installed.getOrDefault(reserve, 0) == 0,
                        "Exactly one shot must consume the reserve before the cast ends");
            });
        }
    }

    private static ResourceLocation assortieId(String path) {
        return ResourceLocation.fromNamespaceAndPath(ASSORTIE, path);
    }

    private record Shot(long tick, float mana, double fireRate, double recoil) {
    }

    private static final class TurretProbe implements AutoCloseable {
        private final GameTestHelper helper;
        private final FakePlayer player;
        private final MagicData data;
        private final ItemStack gun;
        private final List<Shot> shots = new ArrayList<>();
        private final Consumer<AmmoEvent.Amount> countAmmo;
        private final Consumer<ComposeShotEvent> spareAmmo;
        private final Consumer<GunShootEvent.Post> recordShot;
        private int ammoChecks;
        private boolean scheduled;

        private TurretProbe(GameTestHelper helper, ItemStack gun, boolean keepAmmo) {
            this.helper = helper;
            this.gun = gun;
            var level = helper.getLevel();
            player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "like-turret-test"));
            var pos = helper.absolutePos(new BlockPos(1, 2, 1));
            player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, -90, -75);
            level.addNewPlayer(player);
            data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MAX_MANA)).setBaseValue(MANA);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.SPELL_POWER)).setBaseValue(1);
            data.setMana(MANA);
            player.getInventory().setItem(0, gun);
            countAmmo = event -> {
                if (event.getEntity() == player) {
                    ammoChecks++;
                }
            };
            spareAmmo = event -> {
                if (keepAmmo && event.getEntity() == player) {
                    event.getShotProfile().modifyValue(ShotComponents.AMMO_CONSUME_CHANCE,
                            new ValueModifier(-2, ValueModifier.Operation.ADD));
                }
            };
            recordShot = event -> {
                if (event.getEntity() == player) {
                    var profile = event.getShotProfile();
                    shots.add(new Shot(level.getGameTime(), data.getMana(), profile.value(ShotComponents.FIRE_RATE),
                            profile.value(ShotComponents.CAMERA_RECOIL_MULTIPLIER)));
                }
            };
            NeoForge.EVENT_BUS.addListener(countAmmo);
            NeoForge.EVENT_BUS.addListener(spareAmmo);
            NeoForge.EVENT_BUS.addListener(recordShot);
        }

        private boolean start(int spellLevel) {
            return SpellRegistry.LIKE_TURRET.get().attemptInitiateCast(ItemStack.EMPTY, spellLevel, player.level(),
                    player, CastSource.SPELLBOOK, true, "spellbook");
        }

        private void load(int rounds) {
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(rounds));
        }

        private void assertShotOffsets(Long... expected) {
            helper.assertTrue(!shots.isEmpty(), "The cast must fire at least once");
            long first = shots.getFirst().tick;
            helper.assertValueEqual(shots.stream().map(shot -> shot.tick - first).toList(), List.of(expected),
                    "Like Turret shot offsets");
        }

        private void at(int ticks, Runnable action) {
            helper.runAfterDelay(ticks, () -> {
                try {
                    action.run();
                } catch (RuntimeException | Error exception) {
                    cleanup();
                    throw exception;
                }
            });
        }

        private void finishAt(int ticks, Runnable checks) {
            scheduled = true;
            helper.runAfterDelay(ticks, () -> {
                try {
                    checks.run();
                    helper.succeed();
                } finally {
                    cleanup();
                }
            });
        }

        @Override
        public void close() {
            if (!scheduled) {
                cleanup();
            }
        }

        private void cleanup() {
            NeoForge.EVENT_BUS.unregister(countAmmo);
            NeoForge.EVENT_BUS.unregister(spareAmmo);
            NeoForge.EVENT_BUS.unregister(recordShot);
            if (data.isCasting()) {
                Utils.serverSideCancelCast(player);
            }
            player.serverLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(96),
                    bullet -> bullet.getOwner() == player).forEach(Bullet::discard);
            player.discard();
        }
    }
}
