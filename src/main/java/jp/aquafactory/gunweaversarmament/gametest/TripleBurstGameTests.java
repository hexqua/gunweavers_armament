package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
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
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.GunBurstPayload;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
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
public final class TripleBurstGameTests {
    private static final String TEMPLATE = "gametest/basic_floor";
    private static final String ASSORTIE = "artificesassortie";
    private static final int MANA = 125;

    private TripleBurstGameTests() {
    }

    @GameTest(template = TEMPLATE)
    public static void burstPayloadPreservesGunAndBothStates(GameTestHelper helper) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var start = new GunBurstPayload(4294967297L, 6, true);
            var end = new GunBurstPayload(start.gunId(), start.slot(), false);
            GunBurstPayload.STREAM_CODEC.encode(buffer, start);
            GunBurstPayload.STREAM_CODEC.encode(buffer, end);
            helper.assertValueEqual(GunBurstPayload.STREAM_CODEC.decode(buffer), start, "Burst start payload");
            helper.assertValueEqual(GunBurstPayload.STREAM_CODEC.decode(buffer), end, "Burst end payload");
            helper.assertTrue(!buffer.isReadable(), "Both burst packets must decode completely");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void shortGunBlocksOrdinaryFireUntilBurstEnds(GameTestHelper helper) {
        try (var probe = new BurstProbe(helper, new ItemStack(IronsArtificeItems.MUSKET.get()))) {
            probe.load(1);
            FireDelayState.start(probe.player, probe.gun, 40, 1.0F);
            helper.assertTrue(!probe.start(1), "The initial cast must respect an active firing delay");
            FireDelayState.clear(probe.player);
            helper.assertTrue(probe.start(1), "The gun must become eligible after its delay clears");
            FireDelayState.start(probe.player, probe.gun, 40, 1.0F);
            probe.completeCast();
            helper.assertTrue(probe.shots.isEmpty() && probe.data().getMana() == MANA
                            && GunItem.getMagazine(probe.gun).count() == 1,
                    "An active firing delay on the final casting tick must prevent the shot and spell cost");
            FireDelayState.clear(probe.player);
            helper.assertTrue(probe.start(1) && probe.data().getCastDurationRemaining() == 20,
                    "Triple Burst must start a 20-tick cast");
            probe.completeCast();
            helper.assertTrue(probe.shots.size() == 1 && GunItem.getMagazine(probe.gun).isEmpty()
                            && probe.data().getMana() == MANA - 50
                            && probe.data().getPlayerCooldowns().isOnCooldown(SpellRegistry.TRIPLE_BURST.get()),
                    "The opening shot must spend one round and apply the spell cost and cooldown");

            probe.at(2, () -> {
                probe.load(1);
                helper.assertTrue(GunplayManager.tryFire(probe.player, probe.player.getLookAngle())
                                == FireOutcome.EVENT_CANCELLED && GunItem.getMagazine(probe.gun).count() == 1,
                        "A ready short gun must reject ordinary fire during the burst");
            });
            probe.at(5, () -> {
                FireDelayState.start(probe.player, probe.gun, 1, 1.0F);
                helper.assertTrue(GunplayManager.queueEarlyShot(probe.player, probe.player.getLookAngle()),
                        "The normal pipeline must accept a one-tick-early input into its queue");
            });
            probe.finishAt(8, () -> {
                probe.assertTiming();
                helper.assertTrue(probe.ammoEvents == 1 && GunItem.getMagazine(probe.gun).count() == 1
                                && PendingShot.get(probe.player).isEmpty(),
                        "The follow-ups must leave the loaded round in place and discard queued input");
                helper.assertTrue(GunplayManager.tryFire(probe.player, probe.player.getLookAngle()).fired()
                                && GunItem.getMagazine(probe.gun).isEmpty(),
                        "Ordinary fire must resume once the burst and the final fire delay are over");
            });
        }
    }

    // 他のテストが詠唱完了用に送る LevelTickEvent を自然経過の計測から外す。
    @GameTest(template = TEMPLATE, batch = "triple_burst_natural")
    public static void oneRoundSupportsTheFullBurstAfterANaturalCast(GameTestHelper helper) {
        try (var probe = new BurstProbe(helper, new ItemStack(IronsArtificeItems.MUSKET.get()))) {
            probe.load(1);
            probe.at(8, () -> helper.assertTrue(probe.start(1), "One loaded round must allow the cast"));
            probe.at(27, () -> helper.assertTrue(probe.shots.isEmpty() && GunItem.getMagazine(probe.gun).count() == 1,
                    "A cast still in progress must leave the loaded round alone"));
            probe.finishAt(37, () -> {
                probe.assertTiming();
                helper.assertTrue(probe.ammoEvents == 1 && GunItem.getMagazine(probe.gun).isEmpty(),
                        "Both follow-ups must fire after the only loaded round has been spent");
            });
        }
    }

    @GameTest(template = TEMPLATE)
    public static void longGunRetainsItsDelayAndAppliesDamageAndRecoilPerShot(GameTestHelper helper) {
        assertTricorneBurst(helper, false);
    }

    @GameTest(template = TEMPLATE)
    public static void sparedOpeningRoundKeepsTricorneForFollowUps(GameTestHelper helper) {
        assertTricorneBurst(helper, true);
    }

    private static void assertTricorneBurst(GameTestHelper helper, boolean spareRound) {
        try (var probe = new BurstProbe(helper, new ItemStack(IronsArtificeItems.ARQUEBUS.get()))) {
            var modifiers = new GunContainer(probe.gun);
            modifiers.setItem(0, new ItemStack(IronsArtificeItems.HAIR_TRIGGER.get()));
            if (spareRound) {
                modifiers.setItem(1, new ItemStack(IronsArtificeItems.ENCHANTED_BULLET_MODIFIER.get()));
                NeoForge.EVENT_BUS.addListener(probe.spareAmmo);
            }
            var gun = (GunItem) probe.gun.getItem();
            int capacity = gun.magazineCapacity();
            probe.load(capacity);
            var normal = GunplayManager.compose(probe.player, gun.getGun(), probe.gun);
            double damage = normal.value(ShotComponents.DAMAGE) * 0.60;
            double recoil = normal.value(ShotComponents.CAMERA_RECOIL_MULTIPLIER) * 0.60;
            helper.assertTrue(normal.fireDelayTicks() > 3, "The hair-trigger fixture must still have a long delay");
            probe.player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(IronsArtificeItems.TRICORNE_HAT.get()));
            helper.assertTrue(probe.start(5), "A loaded gun must allow a level-five cast");
            probe.completeCast();
            probe.finishAt(7, () -> {
                probe.assertTiming();
                helper.assertTrue(probe.data().getMana() == MANA - 110 && probe.ammoEvents == 1,
                        "The cast must spend level-five mana and evaluate ammo consumption once");
                helper.assertTrue(GunItem.getMagazine(probe.gun).count() == capacity - (spareRound ? 0 : 1),
                        "Tracking shots must leave the opening shot's magazine count unchanged");
                for (int i = 0; i < probe.shots.size(); i++) {
                    var shot = probe.shots.get(i);
                    var expectedDamage = damage * (i == 0 || spareRound ? 1.25 : 1.0);
                    helper.assertTrue(Math.abs(shot.damage - expectedDamage) < 0.0001
                                    && Math.abs(shot.recoil - recoil) < 0.0001,
                            "Unexpected damage or recoil for burst shot " + i + ": " + shot);
                }
                helper.assertTrue(FireDelayState.get(probe.player).duration() == normal.fireDelayTicks()
                                && GunplayManager.tryFire(probe.player, probe.player.getLookAngle())
                                == FireOutcome.FIRE_DELAY_ACTIVE,
                        "The last shot must retain the gun's normal hair-trigger delay");
            });
        }
    }

    @GameTest(template = TEMPLATE)
    public static void ordinaryShotInterruptsCasting(GameTestHelper helper) {
        try (var probe = new BurstProbe(helper, new ItemStack(IronsArtificeItems.MUSKET.get()))) {
            probe.load(1);
            helper.assertTrue(probe.start(1), "A loaded gun must allow casting");
            helper.assertTrue(GunplayManager.tryFire(probe.player, probe.player.getLookAngle()).fired()
                            && !probe.data().isCasting() && probe.data().getMana() == MANA
                            && GunItem.getMagazine(probe.gun).isEmpty(),
                    "Ordinary fire must interrupt the cast and spend only its ordinary round");
            probe.finishAt(8, () -> helper.assertTrue(probe.shots.size() == 1,
                    "The interrupted cast must never schedule a burst"));
        }
    }

    @GameTest(template = TEMPLATE)
    public static void swappingToIdenticalGunCancelsFollowUps(GameTestHelper helper) {
        assertFollowUpsCancelled(helper, probe -> probe.player.getInventory().setItem(0, probe.gun.copy()));
    }

    @GameTest(template = TEMPLATE)
    public static void reloadingCancelsFollowUps(GameTestHelper helper) {
        assertFollowUpsCancelled(helper, probe -> ReloadState.start(probe.gun, 40, 1, 1, null));
    }

    private static void assertFollowUpsCancelled(GameTestHelper helper, Consumer<BurstProbe> interrupt) {
        try (var probe = new BurstProbe(helper, new ItemStack(IronsArtificeItems.MUSKET.get()))) {
            probe.load(1);
            helper.assertTrue(probe.start(1), "A loaded gun must allow casting");
            probe.completeCast();
            probe.at(1, () -> interrupt.accept(probe));
            probe.finishAt(8, () -> helper.assertTrue(probe.shots.size() == 1 && probe.ammoEvents == 1
                            && GunItem.getMagazine(probe.gun).isEmpty(),
                    "An interrupted burst must neither shoot again nor restore the spent round"));
        }
    }

    @GameTest(template = TEMPLATE)
    public static void emptyAssortieGunSpendsOneReserveRound(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ASSORTIE)) {
            helper.succeed();
            return;
        }
        var gun = new ItemStack(BuiltInRegistries.ITEM.get(id("echowork_long_gun")));
        var modifier = new ItemStack(BuiltInRegistries.ITEM.get(id("enchanted_magazine_modifier")));
        var reserve = reserveComponent();
        modifier.set(reserve, 1);
        new GunContainer(gun).setItem(0, modifier);
        try (var probe = new BurstProbe(helper, gun)) {
            probe.load(0);
            helper.assertTrue(probe.start(1), "One reserve round must allow casting with an empty magazine");
            probe.completeCast();
            probe.finishAt(7, () -> {
                probe.assertTiming();
                var installed = new GunContainer(gun).getItem(0);
                helper.assertTrue(GunItem.getMagazine(gun).isEmpty() && installed.is(modifier.getItem())
                                && installed.getOrDefault(reserve, 0) == 0,
                        "The burst must spend exactly the one available reserve round");
            });
        }
    }

    @GameTest(template = TEMPLATE)
    public static void tooltipClampsNegativeMultipliersButAllowsOverHundred(GameTestHelper helper) {
        try (var probe = new BurstProbe(helper, new ItemStack(IronsArtificeItems.MUSKET.get()))) {
            var power = Objects.requireNonNull(probe.player.getAttribute(AttributeRegistry.SPELL_POWER));
            var school = Objects.requireNonNull(probe.player.getAttribute(
                    jp.aquafactory.gunweaversarmament.registry.AttributeRegistry.GUNWEAVING_SPELL_POWER));
            school.setBaseValue(1.0);
            power.setBaseValue(4.0);
            assertTooltip(helper, probe, "120", "0");
            school.setBaseValue(-3.0);
            power.setBaseValue(1.0);
            assertTooltip(helper, probe, "0", "220");
        }
        helper.succeed();
    }

    private static void assertTooltip(GameTestHelper helper, BurstProbe probe, String damage, String recoil) {
        var tooltip = SpellRegistry.TRIPLE_BURST.get().getUniqueInfo(5, probe.player);
        helper.assertTrue(tooltip.get(1).getContents() instanceof TranslatableContents damageInfo
                        && damageInfo.getArgs()[0].equals(damage)
                        && tooltip.get(2).getContents() instanceof TranslatableContents recoilInfo
                        && recoilInfo.getArgs()[0].equals(recoil),
                "Expected tooltip damage and recoil " + damage + "%/" + recoil + "% but got " + tooltip);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ASSORTIE, path);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Integer> reserveComponent() {
        return (DataComponentType<Integer>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(id("enchanted_magazine_ammo"));
    }

    private record Shot(long tick, double damage, double recoil) {}

    private static final class BurstProbe implements AutoCloseable {
        final GameTestHelper helper;
        final FakePlayer player;
        final ItemStack gun;
        final List<Shot> shots = new ArrayList<>();
        final Consumer<ComposeShotEvent> spareAmmo;
        final Consumer<GunShootEvent.Post> recordShot;
        final Consumer<AmmoEvent.Consume> countAmmo;
        int ammoEvents;
        boolean scheduled;

        BurstProbe(GameTestHelper helper, ItemStack gun) {
            this.helper = helper;
            this.gun = gun;
            var level = helper.getLevel();
            player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "triple-burst-test"));
            var pos = helper.absolutePos(new BlockPos(1, 2, 1));
            player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, -90, -75);
            level.addNewPlayer(player);
            data().setServerPlayer(player);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MAX_MANA)).setBaseValue(MANA);
            data().setMana(MANA);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            player.getInventory().setItem(0, gun);
            spareAmmo = event -> {
                if (event.getEntity() == player) {
                    event.getShotProfile().modifyValue(ShotComponents.AMMO_CONSUME_CHANCE,
                            new ValueModifier(-2, ValueModifier.Operation.ADD));
                }
            };
            recordShot = event -> {
                if (event.getEntity() == player) {
                    var profile = event.getShotProfile();
                    shots.add(new Shot(level.getGameTime(), profile.value(ShotComponents.DAMAGE),
                            profile.value(ShotComponents.CAMERA_RECOIL_MULTIPLIER)));
                }
            };
            countAmmo = event -> {
                if (event.getEntity() == player) {
                    ammoEvents++;
                }
            };
            NeoForge.EVENT_BUS.addListener(recordShot);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, AmmoEvent.Consume.class, countAmmo);
        }

        MagicData data() {
            return MagicData.getPlayerMagicData(player);
        }

        void load(int rounds) {
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(rounds));
        }

        boolean start(int spellLevel) {
            return SpellRegistry.TRIPLE_BURST.get().attemptInitiateCast(ItemStack.EMPTY, spellLevel, player.level(),
                    player, CastSource.SPELLBOOK, true, "spellbook");
        }

        void completeCast() {
            var data = data();
            while (data.getCastDurationRemaining() > 0) {
                data.handleCastDuration();
            }
            NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
        }

        void assertTiming() {
            long start = shots.getFirst().tick;
            var offsets = shots.stream().map(shot -> shot.tick - start).toList();
            helper.assertValueEqual(offsets, List.of(0L, 3L, 6L), "Burst shot ticks");
        }

        void at(int ticks, Runnable task) {
            helper.runAfterDelay(ticks, () -> {
                try {
                    task.run();
                } catch (RuntimeException | Error exception) {
                    cleanup();
                    throw exception;
                }
            });
        }

        void finishAt(int ticks, Runnable checks) {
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
            NeoForge.EVENT_BUS.unregister(spareAmmo);
            NeoForge.EVENT_BUS.unregister(recordShot);
            NeoForge.EVENT_BUS.unregister(countAmmo);
            player.serverLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(96),
                    bullet -> bullet.getOwner() == player).forEach(Bullet::discard);
            player.discard();
        }
    }
}
