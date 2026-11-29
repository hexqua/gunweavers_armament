package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.api.ComposeShotEvent;
import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.damage.DamageSources;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.HitEntityAccumulator;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class CondenseBulletGameTests {
    // 詠唱完了時の LevelTickEvent を手動送信するため、自然経過を測るテストと分離する。
    private static final String BATCH = "condense_bullet";
    private static final int MANA = 400;
    private static final String ASSORTIE = "artificesassortie";
    private static final String CODEX = "apprenticecodex";

    private CondenseBulletGameTests() {
    }

    @GameTest(template = "gametest/basic_floor", batch = BATCH)
    public static void condenseBulletRespectsGunAndCastState(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var gun = equip(player, new ItemStack(IronsArtificeItems.MUSKET.get()), 0);
            helper.assertTrue(!start(player, 1), "An empty gun must reject Condense Bullet");
            setRounds(gun, 3);
            ReloadState.start(gun, 40, 1, 1, null);
            helper.assertTrue(!start(player, 1), "A reloading gun must reject the spell");
            ReloadState.remove(gun);
            FireDelayState.start(player, gun, 40, 1);
            helper.assertTrue(!start(player, 1), "An active fire delay must reject the spell");
            FireDelayState.clear(player);

            helper.assertTrue(start(player, 1), "A loaded gun ready to fire must start the cast");
            player.getInventory().setItem(0, gun.copy());
            tickCast(player);
            helper.assertTrue(GunItem.getMagazine(gun).count() == 3 && bullets(player).isEmpty()
                    && magic(player).getMana() == MANA, "Swapping to an identical copy must cancel the cast");
            player.getInventory().setItem(0, gun);

            helper.assertTrue(start(player, 1), "The gun must allow casting after the swap");
            setRounds(gun, 0);
            tickCast(player);
            helper.assertTrue(bullets(player).isEmpty() && magic(player).getMana() == MANA,
                    "A magazine emptied during the cast must reject the shot before its mana cost");
            setRounds(gun, 3);

            helper.assertTrue(start(player, 1), "The gun must allow casting again");
            helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()).fired()
                    && !magic(player).isCasting() && magic(player).getMana() == MANA
                    && GunItem.getMagazine(gun).count() == 2 && bullets(player).size() == 1,
                    "An ordinary shot must fire and cancel the spell without its mana or magazine cost");
        });
        withPlayer(helper, player -> {
            var gun = equip(player, new ItemStack(IronsArtificeItems.MUSKET.get()), 3);
            Consumer<GunAboutToShootEvent> veto = event -> {
                if (event.getEntity() == player) {
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(veto);
            try {
                helper.assertTrue(start(player, 1), "The cast must start before the shot is vetoed");
                tickCast(player);
                helper.assertTrue(GunItem.getMagazine(gun).count() == 3 && bullets(player).isEmpty(),
                        "A vetoed shot must leave all rounds in the gun");
            } finally {
                NeoForge.EVENT_BUS.unregister(veto);
            }
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor", batch = BATCH)
    public static void condenseBulletScalesDamageAndAlwaysConsumesAmmo(GameTestHelper helper) {
        verifyShot(helper, 1, 100, -1, 1.5);
        verifyShot(helper, 2, 100, 1, 1.757142857);
        verifyShot(helper, 10, 100, 1, 2.58);
        verifyShot(helper, 60, 100, 1, 3.133846154);
        verifyShot(helper, 10, 400, 1, 6.24);
        verifyShot(helper, 10, -220, 1, 0.0);
        verifyShot(helper, 10, -160, 1, 0.0);
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor", batch = BATCH)
    public static void condenseBulletTooltipShowsCurrentOrBaseAmmoDamage(GameTestHelper helper) {
        assertAmmoTooltip(helper, null, ".no_gun", "20");
        withPlayer(helper, player -> {
            player.getAttribute(AttributeRegistry.SPELL_POWER).setBaseValue(1.25);
            assertAmmoTooltip(helper, player, ".no_gun", "25");
            var gun = equip(player, new ItemStack(IronsArtificeItems.MUSKET.get()), 10);
            assertAmmoTooltip(helper, player, "", "190");
            setRounds(gun, 0);
            assertAmmoTooltip(helper, player, "", "100");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor", batch = BATCH)
    public static void condenseBulletUsesAndConsumesAssortieReserve(GameTestHelper helper) {
        if (ModList.get().isLoaded(ASSORTIE)) {
            withPlayer(helper, player -> {
                var gun = equip(player, item(ASSORTIE, "echowork_long_gun"), 0);
                addReserve(gun, 0, 2);
                new GunContainer(gun).setItem(1, item(ASSORTIE, "juggling_reload_coin"));
                double damage = baseDamage(player, gun);
                assertCast(helper, player, 10);
                var bullet = onlyBullet(helper, player);
                near(helper, bullet.getProfile().value(ShotComponents.DAMAGE), damage * 1.757142857,
                        "Reserve-only ammunition must enable casting and increase the shot's damage");
                helper.assertTrue(reserve(gun, 0) == 0, "The reserve-only shot must consume all effective rounds");
                assertJugglingCoin(helper, player, bullet);
            });
            withPlayer(helper, player -> {
                var gun = equip(player, item(ASSORTIE, "echowork_long_gun"), 3);
                addReserve(gun, 0, 2);
                assertAmmoTooltip(helper, player, "", "148");
                double damage = baseDamage(player, gun);
                withChance(player, -1, () -> assertCast(helper, player, 10));
                near(helper, onlyBullet(helper, player).getProfile().value(ShotComponents.DAMAGE), damage * 2.22,
                        "Normal and reserve rounds must both contribute to damage");
                helper.assertTrue(GunItem.getMagazine(gun).isEmpty() && reserve(gun, 0) == 0,
                        "Ammo conservation must not spare normal or reserve rounds");
                assertNoRefundMessage(helper, player);
            });
        }
        helper.succeed();
    }

    private static void assertAmmoTooltip(GameTestHelper helper, ServerPlayer player, String suffix, String percent) {
        var lines = SpellRegistry.CONDENSE_BULLET.get().getUniqueInfo(10, player);
        helper.assertTrue(lines.size() == 3 && lines.get(2).getContents() instanceof TranslatableContents line
                        && line.getKey().equals("ui.gunweaversarmament.tooltip.damage_per_ammo" + suffix)
                        && line.getArgs()[0].equals(percent),
                "Expected ammo tooltip " + suffix + " with value " + percent + ", got " + lines);
    }

    @GameTest(template = "gametest/basic_floor", batch = BATCH)
    public static void condenseBulletAppliesSpellResistanceOnce(GameTestHelper helper) {
        verifyResistance(helper, null, null, 0.56);
        if (ModList.get().isLoaded(ASSORTIE)) {
            verifyResistance(helper, ASSORTIE, "spell_imbuement_modifier", 0.8);
        }
        if (ModList.get().isLoaded(CODEX)) {
            verifyResistance(helper, CODEX, "spellbound_arms_module", 0.8);
        }
        helper.succeed();
    }

    private static void verifyShot(GameTestHelper helper, int rounds, double power, double chance,
                                   double multiplier) {
        withPlayer(helper, player -> {
            var gun = equip(player, new ItemStack(IronsArtificeItems.MUSKET.get()), rounds);
            player.getAttribute(AttributeRegistry.SPELL_POWER).setBaseValue(power / 100);
            double damage = baseDamage(player, gun);
            withChance(player, chance, () -> assertCast(helper, player, 10));
            near(helper, onlyBullet(helper, player).getProfile().value(ShotComponents.DAMAGE), damage * multiplier,
                    "Unexpected damage multiplier for rounds=" + rounds + ", power=" + power);
            helper.assertTrue(GunItem.getMagazine(gun).isEmpty(), "All magazine rounds must be consumed");
            assertNoRefundMessage(helper, player);
        });
    }

    private static void verifyResistance(GameTestHelper helper, String mod, String modifier, double multiplier) {
        withPlayer(helper, player -> {
            var gun = equip(player, new ItemStack(IronsArtificeItems.MUSKET.get()), 2);
            if (mod != null) {
                new GunContainer(gun).setItem(0, item(mod, modifier));
            }
            var target = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
            try {
                target.getAttribute(AttributeRegistry.SPELL_RESIST).setBaseValue(1.2);
                target.getAttribute(jp.aquafactory.gunweaversarmament.registry.AttributeRegistry.GUNWEAVING_MAGIC_RESIST)
                        .setBaseValue(1.2);
                assertCast(helper, player, 1);
                var condensed = onlyBullet(helper, player);
                near(helper, observeDamage(target, condensed, player, 10), 10 * multiplier,
                        "Condensed bullet resistance for " + mod);
                condensed.discard();
                if (mod == null) {
                    FireDelayState.clear(player);
                    setRounds(gun, 1);
                    helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()).fired(),
                            "A regular follow-up shot must fire");
                    target.invulnerableTime = 0;
                    near(helper, observeDamage(target, onlyBullet(helper, player), player, 5), 5,
                            "Ordinary shots must keep their original damage");
                }
            } finally {
                target.discard();
            }
        });
    }

    private static double observeDamage(LivingEntity target, Bullet bullet,
                                        ServerPlayer owner, float amount) {
        var observed = new ArrayList<Float>();
        Consumer<LivingIncomingDamageEvent> observe = event -> {
            if (event.getEntity() == target && event.getSource().getDirectEntity() == bullet) {
                observed.add(event.getAmount());
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingIncomingDamageEvent.class, observe);
        try {
            target.hurt(DamageSources.bullet(target.level(), bullet, owner), amount);
            return observed.getFirst();
        } finally {
            NeoForge.EVENT_BUS.unregister(observe);
        }
    }

    private static void assertCast(GameTestHelper helper, ServerPlayer player, int spellLevel) {
        var spell = SpellRegistry.CONDENSE_BULLET.get();
        helper.assertTrue(start(player, spellLevel) && magic(player).getCastDurationRemaining() == 20,
                "Condense Bullet must start a twenty-tick cast");
        tickCast(player);
        helper.assertTrue(!magic(player).isCasting() && spell.getSpellCooldown() == 100
                        && magic(player).getPlayerCooldowns().isOnCooldown(spell)
                        && magic(player).getMana() <= MANA - 50 - 10 * (spellLevel - 1),
                "The cast must finish, pay at least the spell's mana cost, and apply the cooldown");
    }

    private static boolean start(ServerPlayer player, int spellLevel) {
        return SpellRegistry.CONDENSE_BULLET.get().attemptInitiateCast(
                ItemStack.EMPTY, spellLevel, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
    }

    private static void tickCast(ServerPlayer player) {
        var data = magic(player);
        while (data.getCastDurationRemaining() > 0) {
            data.handleCastDuration();
        }
        NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
    }

    private static void assertJugglingCoin(GameTestHelper helper, ServerPlayer player, Bullet bullet) {
        var target = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
        var hit = new EntityHitResult(target);
        var level = helper.getLevel();
        var coinType = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath(
                ASSORTIE, "juggling_reload_coin"));
        var area = target.getBoundingBox().inflate(4);
        var before = level.getEntities(coinType, area, entity -> true);
        try {
            for (var effect : bullet.getProfile().peek(ShotComponents.ON_HIT).all()) {
                effect.onHit(level, bullet, hit, new HitEntityAccumulator());
            }
            helper.assertTrue(level.getEntities(coinType, area, entity -> !before.contains(entity)).size() == 1,
                    "Juggling Reload must recognize the shot that emptied reserve ammunition");
        } finally {
            level.getEntities(coinType, area, entity -> !before.contains(entity)).forEach(entity -> entity.discard());
            target.discard();
        }
    }

    private static void withChance(ServerPlayer player, double chance, Runnable test) {
        Consumer<ComposeShotEvent> listener = event -> {
            if (event.getEntity() == player) {
                event.getShotProfile().modifyValue(ShotComponents.AMMO_CONSUME_CHANCE,
                        new ValueModifier(chance - 1, ValueModifier.Operation.MULTIPLY_TOTAL));
            }
        };
        NeoForge.EVENT_BUS.addListener(listener);
        try {
            test.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }

    private static double baseDamage(ServerPlayer player, ItemStack gun) {
        return GunplayManager.compose(player, ((GunItem) gun.getItem()).getGun(), gun).value(ShotComponents.DAMAGE);
    }

    private static ItemStack equip(ServerPlayer player, ItemStack gun, int rounds) {
        setRounds(gun, rounds);
        player.getInventory().setItem(0, gun);
        return gun;
    }

    private static void setRounds(ItemStack gun, int rounds) {
        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(rounds));
    }

    private static ItemStack item(String mod, String path) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(mod, path)));
    }

    private static void addReserve(ItemStack gun, int slot, int rounds) {
        var modifier = item(ASSORTIE, "enchanted_magazine_modifier");
        modifier.set(reserveComponent(), rounds);
        new GunContainer(gun).setItem(slot, modifier);
    }

    private static int reserve(ItemStack gun, int slot) {
        return new GunContainer(gun).getItem(slot).getOrDefault(reserveComponent(), 0);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Integer> reserveComponent() {
        return (DataComponentType<Integer>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                ResourceLocation.fromNamespaceAndPath(ASSORTIE, "enchanted_magazine_ammo"));
    }

    private static void assertNoRefundMessage(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(!((TestPlayer) player).refundedAmmo, "The shot must not show an ammo refund message");
    }

    private static Bullet onlyBullet(GameTestHelper helper, ServerPlayer player) {
        var shots = bullets(player);
        helper.assertTrue(shots.size() == 1, "Expected one bullet, got " + shots.size());
        return shots.getFirst();
    }

    private static List<Bullet> bullets(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(8),
                bullet -> bullet.getOwner() == player);
    }

    private static MagicData magic(ServerPlayer player) {
        return MagicData.getPlayerMagicData(player);
    }

    private static void near(GameTestHelper helper, double actual, double expected, String reason) {
        helper.assertTrue(Math.abs(actual - expected) < 0.001, reason + ": expected " + expected + ", got " + actual);
    }

    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> test) {
        var player = new TestPlayer(helper);
        var level = helper.getLevel();
        level.addNewPlayer(player);
        try {
            SpellConfigManager.onDatapackSync(new OnDatapackSyncEvent(level.getServer().getPlayerList(), player));
            magic(player).setServerPlayer(player);
            player.getAttribute(AttributeRegistry.MAX_MANA).setBaseValue(MANA);
            magic(player).setMana(MANA);
            player.getAttribute(AttributeRegistry.MANA_REGEN).setBaseValue(0);
            test.accept(player);
        } finally {
            bullets(player).forEach(Bullet::discard);
            player.discard();
        }
    }

    private static final class TestPlayer extends FakePlayer {
        private boolean refundedAmmo;

        private TestPlayer(GameTestHelper helper) {
            super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "condense-test"));
            var pos = helper.absolutePos(new BlockPos(1, 2, 1));
            moveTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0, 0);
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            if (message.getContents() instanceof TranslatableContents text
                    && text.getKey().equals("irons_artifice.tooltip.refunded_ammo")) {
                refundedAmmo = true;
            }
        }
    }
}
