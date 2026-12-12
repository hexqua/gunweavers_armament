package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.api.AmmoEvent;
import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.item.BulletContainerItem;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.events.ChangeManaEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.util.Utils;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.config.ServerConfig;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualAmmo;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class JointMagazineGameTests {
    private static final String TEMPLATE = "gametest/basic_floor";
    private static final String BATCH = "joint_magazine";

    private JointMagazineGameTests() {
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void rejectsSemiAutoMissingReserveAndActiveFireDelay(GameTestHelper helper) {
        try (var probe = new Probe(helper)) {
            var semi = IronsArtificeItems.ARQUEBUS.toStack();
            probe.player.getInventory().setItem(0, semi);
            probe.setLooseRounds(1);
            helper.assertTrue(!probe.start(CastSource.SPELLBOOK), "A semi-automatic gun must reject the cast");
            probe.player.getInventory().setItem(0, probe.gun);
            probe.setLooseRounds(0);
            GunItem.setMagazine(probe.gun, GunItem.getMagazine(probe.gun).with(1));
            helper.assertTrue(!probe.start(CastSource.SPELLBOOK), "Loaded rounds alone must not enable the cast");
            probe.setLooseRounds(1);
            FireDelayState.start(probe.player, probe.gun, 4, 1.0F);
            helper.assertTrue(!probe.start(CastSource.SPELLBOOK), "An active fire delay must reject the cast");
            helper.assertTrue(!probe.data.isCasting() && probe.data.getMana() == 100
                            && GunplayManager.countBullets(probe.player) == 1 && probe.shots.isEmpty(),
                    "Failed starts must preserve both resources and produce no shots");
            helper.succeed();
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void firesFromLooseRoundsBoxAndManualWithAnEmptyMagazine(GameTestHelper helper) {
        assertReserveOrder(helper, false, List.of(new Reserve(0, 1, 1), new Reserve(0, 0, 1), new Reserve(0, 0, 0)));
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void honorsManualPriority(GameTestHelper helper) {
        assertReserveOrder(helper, true, List.of(new Reserve(1, 1, 0), new Reserve(0, 1, 0), new Reserve(0, 0, 0)));
    }

    private static void assertReserveOrder(GameTestHelper helper, boolean manualFirst, List<Reserve> expected) {
        try (var probe = new Probe(helper)) {
            probe.manual = equipManual(probe.player, manualFirst);
            probe.box = IronsArtificeItems.BULLET_BOX.toStack();
            probe.player.getInventory().setItem(9, probe.box);
            BulletContainerItem.storeInPouches(probe.player.getInventory(), IronsArtificeItems.BULLET.toStack(1));
            probe.setLooseRounds(1);
            new GunContainer(probe.gun).setItem(0, IronsArtificeItems.ENCHANTED_BULLET_MODIFIER.toStack());
            helper.assertTrue(probe.start(CastSource.SPELLBOOK), "An empty automatic gun with reserves must cast");
            helper.assertValueEqual(GunplayManager.tryFire(probe.player, probe.player.getLookAngle()),
                    FireOutcome.EVENT_CANCELLED, "Ordinary fire immediately after starting the cast");
            probe.finishAt(20, () -> {
                helper.assertValueEqual(probe.shots.stream().map(Shot::reserve).toList(), expected, "Reserve order");
                long first = probe.shots.getFirst().tick();
                helper.assertValueEqual(probe.shots.stream().map(shot -> shot.tick() - first).toList(),
                        List.of(0L, 4L, 8L), "Normal full-auto shot spacing");
                helper.assertTrue(!probe.data.isCasting() && GunItem.getMagazine(probe.gun).isEmpty()
                                && probe.magazineConsumes == 0,
                        "Reserve exhaustion must stop the cast without standard ammo consumption");
                probe.assertNotice("ui.gunweaversarmament.canceled_by insufficient_ammo");
            });
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void singleRoundGunStopsAfterTwoShotsAndNamesTheGun(GameTestHelper helper) {
        try (var probe = new Probe(helper)) {
            var gun = IronsArtificeItems.FLINTLOCK_PISTOL.toStack();
            new GunContainer(gun).setItem(0, IronsArtificeItems.MECHANICAL_REPEATER.toStack());
            probe.player.getInventory().setItem(0, gun);
            probe.setLooseRounds(5);
            helper.assertTrue(probe.start(CastSource.COMMAND), "A full-auto gun with a one-round magazine must cast");
            probe.finishAt(8, () -> {
                helper.assertValueEqual(probe.shots.size(), 2, "Two shots for a one-round magazine at 200 percent");
                helper.assertTrue(!probe.data.isCasting() && GunItem.getMagazine(gun).count() == 1
                                && GunplayManager.countBullets(probe.player) == 3 && probe.data.getMana() == 80,
                        "The shot limit must preserve the magazine and the resources for a third shot");
                probe.assertNotice("ui.gunweaversarmament.canceled_by magazine_size", gun.getHoverName());
            });
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void configuredMultiplierUsesTheSamePrecisionForDisplayAndShots(GameTestHelper helper) {
        try (var probe = new Probe(helper)) {
            var gun = IronsArtificeItems.BLUNDERBUSS.toStack();
            new GunContainer(gun).setItem(0, IronsArtificeItems.MECHANICAL_REPEATER.toStack());
            var setting = ServerConfig.JOINT_MAGAZINE.fireCountMultiplierSetting;
            var spell = SpellRegistry.JOINT_MAGAZINE.get();
            var defaultInfo = (TranslatableContents) spell.getUniqueInfo(1, null).getLast().getContents();
            helper.assertValueEqual(defaultInfo.getArgs()[0], "2", "Default multiplier without a gun");
            double previous = setting.get();
            try {
                setting.set(1.249);
                var multiplierInfo = (TranslatableContents) spell.getUniqueInfo(1, null).getLast().getContents();
                helper.assertValueEqual(multiplierInfo.getArgs()[0], "1.25", "Multiplier rounded to two decimal places");
                probe.player.getInventory().setItem(0, gun);
                var gunInfo = (TranslatableContents) spell.getUniqueInfo(1, probe.player).getLast().getContents();
                helper.assertValueEqual(gunInfo.getArgs()[0], 3L, "Two rounds at the displayed 1.25 multiplier round to 3");
                probe.setLooseRounds(5);
                helper.assertTrue(probe.start(CastSource.COMMAND), "The cast must snapshot the configured shot limit");
            } finally {
                setting.set(previous);
            }
            probe.finishAt(8, () -> helper.assertValueEqual(probe.shots.size(), 3, "Rounded configured shot limit"));
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void exactShotManaFiresAndTheNextShotCannotSpendAmmo(GameTestHelper helper) {
        try (var probe = new Probe(helper)) {
            GunItem.setMagazine(probe.gun, GunItem.getMagazine(probe.gun).with(2));
            probe.setLooseRounds(3);
            probe.data.setMana(20);
            helper.assertTrue(probe.start(CastSource.SPELLBOOK), "The opening interval and one shot must be affordable");
            probe.finishAt(8, () -> {
                helper.assertValueEqual(probe.shots.size(), 1, "Shots affordable after the opening interval");
                helper.assertTrue(probe.data.getMana() == 0 && GunplayManager.countBullets(probe.player) == 2
                                && GunItem.getMagazine(probe.gun).count() == 2 && !probe.data.isCasting(),
                        "Missing additional mana must preserve the remaining reserve and original magazine");
            });
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void cancelledShotDoesNotPayAndDoesNotStartFireDelay(GameTestHelper helper) {
        try (var probe = new Probe(helper)) {
            probe.setLooseRounds(1);
            probe.cancelShots = true;
            helper.assertTrue(probe.start(CastSource.SPELLBOOK), "The cast must reach the shot cancellation");
            probe.finishAt(4, () -> helper.assertTrue(!probe.data.isCasting() && probe.shots.isEmpty()
                            && probe.data.getMana() == 90 && GunplayManager.countBullets(probe.player) == 1
                            && !FireDelayState.isActive(probe.player, probe.gun),
                    "Cancelled shot must spend only the standard opening mana and preserve the reserve"));
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void roundsAdjustedDurationAndStopsOnGunSwap(GameTestHelper helper) {
        try (var probe = new Probe(helper)) {
            var stat = Objects.requireNonNull(probe.player.getAttribute(AttributeRegistry.CAST_TIME_REDUCTION));
            var spell = SpellRegistry.JOINT_MAGAZINE.get();
            stat.setBaseValue(1);
            helper.assertValueEqual(spell.getEffectiveCastTime(1, probe.player), 60, "Default duration");
            stat.setBaseValue(1.1);
            probe.setLooseRounds(4);
            helper.assertTrue(probe.start(CastSource.SPELLBOOK), "Adjusted cast must start");
            helper.assertValueEqual(probe.data.getCastDuration(), 70, "Rounded started duration");
            helper.runAfterDelay(2, () -> probe.player.getInventory().setItem(0, IronsArtificeItems.CLOCKWORK_RIFLE.toStack()));
            probe.finishAt(8, () -> helper.assertTrue(!probe.data.isCasting() && probe.shots.size() == 1
                            && GunplayManager.countBullets(probe.player) == 3,
                    "Swapping to another copy of the same gun must stop the channel"));
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void additionalManaUsesTheStandardChangeEvent(GameTestHelper helper) {
        try (var probe = new Probe(helper)) {
            probe.setLooseRounds(1);
            probe.reduceShotManaCost = true;
            helper.assertTrue(probe.start(CastSource.COMMAND), "The cast must start without standard mana charges");
            probe.finishAt(8, () -> {
                helper.assertValueEqual(probe.shots.size(), 1, "Shots with adjusted mana consumption");
                helper.assertValueEqual(probe.data.getMana(), 95F, "Mana after the listener adjusts the 10-mana charge");
                helper.assertValueEqual(GunplayManager.countBullets(probe.player), 0, "Reserve after the shot");
            });
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH)
    public static void creativeNeedsNeitherReserveNorPerShotMana(GameTestHelper helper) {
        try (var probe = new Probe(helper)) {
            probe.player.setGameMode(GameType.CREATIVE);
            probe.data.setMana(0);
            helper.assertTrue(probe.start(CastSource.COMMAND), "A creative player can cast without reserves");
            probe.finishAt(8, () -> helper.assertTrue(probe.shots.size() >= 2 && probe.data.getMana() == 0
                            && GunItem.getMagazine(probe.gun).isEmpty(),
                    "Creative shots must proceed without any ammo or additional mana"));
        }
    }

    @SuppressWarnings("unchecked")
    private static ItemStack equipManual(FakePlayer player, boolean prioritizeManual) {
        var book = ItemRegistry.MARSHALS_SPELL_MANUAL.toStack();
        var component = (DataComponentType<MarshalManualAmmo.Ammo>) BuiltInRegistries.DATA_COMPONENT_TYPE
                .get(ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "marshal_manual_ammo"));
        book.set(component, new MarshalManualAmmo.Ammo(1, prioritizeManual));
        Utils.setPlayerSpellbookStack(player, book);
        return book;
    }

    private record Shot(long tick, Reserve reserve) {
    }

    private record Reserve(int loose, int box, int manual) {
    }

    private static final class Probe implements AutoCloseable {
        private final GameTestHelper helper;
        private final FakePlayer player;
        private final MagicData data;
        private final ItemStack gun = IronsArtificeItems.CLOCKWORK_RIFLE.toStack();
        private final List<Shot> shots = new ArrayList<>();
        private final List<Component> actionBar = new ArrayList<>();
        private final Consumer<GunShootEvent.Post> recordShot;
        private final Consumer<GunAboutToShootEvent> cancelShot;
        private final Consumer<AmmoEvent.Consume> recordMagazineConsume;
        private final Consumer<ChangeManaEvent> adjustMana;
        private ItemStack box = ItemStack.EMPTY;
        private ItemStack manual = ItemStack.EMPTY;
        private boolean cancelShots;
        private boolean reduceShotManaCost;
        private int magazineConsumes;
        private boolean scheduled;

        private Probe(GameTestHelper helper) {
            this.helper = helper;
            var level = helper.getLevel();
            player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "joint-magazine-test")) {
                @Override
                public void displayClientMessage(@NotNull Component message, boolean overlay) {
                    if (overlay) {
                        actionBar.add(message);
                    }
                    super.displayClientMessage(message, overlay);
                }
            };
            var pos = helper.absolutePos(new BlockPos(1, 2, 1));
            player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, -90, -75);
            level.addNewPlayer(player);
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(0));
            player.getInventory().setItem(0, gun);
            data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            data.setMana(100);
            recordShot = event -> {
                if (event.getEntity() == player) {
                    shots.add(new Shot(level.getGameTime(), new Reserve(player.getInventory().getItem(10).getCount(),
                            box.isEmpty() ? 0 : BulletContainerItem.count(box), MarshalManualAmmo.available(manual))));
                }
            };
            cancelShot = event -> {
                if (cancelShots && event.getEntity() == player) {
                    event.setCanceled(true);
                }
            };
            recordMagazineConsume = event -> {
                if (event.getEntity() == player) {
                    magazineConsumes++;
                }
            };
            adjustMana = event -> {
                if (reduceShotManaCost && event.getMagicData() == data && event.getNewMana() < event.getOldMana()) {
                    event.setNewMana(event.getOldMana() - 5);
                }
            };
            NeoForge.EVENT_BUS.addListener(recordShot);
            NeoForge.EVENT_BUS.addListener(cancelShot);
            NeoForge.EVENT_BUS.addListener(recordMagazineConsume);
            NeoForge.EVENT_BUS.addListener(adjustMana);
        }

        private boolean start(CastSource source) {
            return SpellRegistry.JOINT_MAGAZINE.get().attemptInitiateCast(ItemStack.EMPTY, 1, player.level(),
                    player, source, true, "spellbook");
        }

        private void setLooseRounds(int rounds) {
            player.getInventory().setItem(10, IronsArtificeItems.BULLET.toStack(rounds));
        }

        private void assertNotice(String key, Object... args) {
            var expected = Component.translatable(key, args).withStyle(ChatFormatting.YELLOW);
            helper.assertValueEqual(actionBar.stream().filter(expected::equals).count(), 1L, "Yellow action bar: " + key);
        }

        private void finishAt(int ticks, Runnable check) {
            scheduled = true;
            helper.runAfterDelay(ticks, () -> {
                try {
                    check.run();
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
            NeoForge.EVENT_BUS.unregister(recordShot);
            NeoForge.EVENT_BUS.unregister(cancelShot);
            NeoForge.EVENT_BUS.unregister(recordMagazineConsume);
            NeoForge.EVENT_BUS.unregister(adjustMana);
            if (data.isCasting()) {
                Utils.serverSideCancelCast(player);
            }
            player.serverLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(96),
                    bullet -> bullet.getOwner() == player).forEach(Bullet::discard);
            player.discard();
        }
    }
}
