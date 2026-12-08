package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class QuickBulletGameTests {
    private static final int MANA = 80;

    private QuickBulletGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void quickBulletScalesOnlyItsOwnShot(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var gun = new ItemStack(IronsArtificeItems.MUSKET.get());
            player.getInventory().setItem(0, gun);
            float ordinaryDamage = fireOrdinaryShot(helper, player, gun);
            helper.assertTrue(ordinaryDamage > 0, "The ordinary musket round must deal damage");

            var data = MagicData.getPlayerMagicData(player);
            var spellPower = Objects.requireNonNull(player.getAttribute(AttributeRegistry.SPELL_POWER));
            record DamageCase(int level, double powerMultiplier, int manaCost, float damageMultiplier) {}
            var cases = List.of(
                    new DamageCase(1, 6, 20, 0.30F),
                    new DamageCase(2, 1, 22, 0.35F),
                    new DamageCase(8, 1, 34, 0.65F),
                    new DamageCase(5, 2.75, 28, 0.85F),
                    new DamageCase(5, 3, 28, 0.86F),
                    new DamageCase(5, 6, 28, 0.95F));
            for (var testCase : cases) {
                resetShot(player);
                spellPower.setBaseValue(testCase.powerMultiplier());
                helper.assertTrue(GunItem.getMagazine(gun).isEmpty(), "The spell must start with an empty magazine");
                assertCastFires(helper, player, testCase.level(), testCase.manaCost());

                float expected = ordinaryDamage * testCase.damageMultiplier();
                float actual = singleBulletDamage(helper, player);
                helper.assertTrue(Math.abs(actual - expected) < 0.001F,
                        "Quick Bullet damage for " + testCase + ": expected " + expected + ", got " + actual);
                helper.assertTrue(GunItem.getMagazine(gun).isEmpty(), "Quick Bullet must leave the magazine empty");

                FireDelayState.clear(player);
                helper.assertTrue(!start(player, testCase.level()) && data.getMana() == MANA - testCase.manaCost()
                                && bullets(player).size() == 1,
                        "The spell cooldown must reject a second cast even after the gun's delay is cleared");

                bullets(player).forEach(Bullet::discard);
                float ordinaryAfter = fireOrdinaryShot(helper, player, gun);
                helper.assertTrue(Math.abs(ordinaryAfter - ordinaryDamage) < 0.001F,
                        "The next ordinary round must use the original damage");
            }
        });
    }

    @GameTest(template = "gametest/basic_floor")
    public static void quickBulletRespectsGunReadinessAndChargesByLevel(GameTestHelper helper) {
        withPlayer(helper, player -> {
            assertCastRejected(helper, player, "An empty main hand");
            var gun = new ItemStack(IronsArtificeItems.MUSKET.get());
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(0));
            player.getInventory().setItem(0, gun);

            ReloadState.start(gun, 40, 1, 1, null);
            assertCastRejected(helper, player, "A reloading gun");
            ReloadState.remove(gun);

            FireDelayState.start(player, gun, 40, 1);
            assertCastRejected(helper, player, "A gun with an active firing delay");
            FireDelayState.clear(player);

            assertCastFires(helper, player, 1, 20);
            helper.assertTrue(FireDelayState.isActive(player, gun), "Quick Bullet must start the gun's firing delay");
            resetShot(player);
            assertCastFires(helper, player, 8, 34);
        });
    }

    private static void assertCastFires(GameTestHelper helper, ServerPlayer player, int spellLevel, int manaCost) {
        var spell = SpellRegistry.QUICK_BULLET.get();
        var data = MagicData.getPlayerMagicData(player);
        helper.assertTrue(start(player, spellLevel), "Quick Bullet must start with a ready gun");
        helper.assertTrue(data.getCastDurationRemaining() == 0, "Quick Bullet must have zero cast duration");
        NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
        helper.assertTrue(!data.isCasting(), "Quick Bullet must finish on its first casting tick");
        helper.assertTrue(bullets(player).size() == 1,
                "Expected one Quick Bullet round on the first casting tick, got " + bullets(player).size());
        helper.assertTrue(data.getMana() == MANA - manaCost,
                "Expected " + (MANA - manaCost) + " mana after Quick Bullet, got " + data.getMana());
        helper.assertTrue(spell.getSpellCooldown() == 10,
                "Expected a ten-tick base cooldown for Quick Bullet, got " + spell.getSpellCooldown());
        helper.assertTrue(data.getPlayerCooldowns().isOnCooldown(spell), "Quick Bullet must start its cooldown");
    }

    private static void assertCastRejected(GameTestHelper helper, ServerPlayer player, String condition) {
        var data = MagicData.getPlayerMagicData(player);
        helper.assertTrue(!start(player, 1) && !data.isCasting() && data.getMana() == MANA && bullets(player).isEmpty()
                        && !data.getPlayerCooldowns().isOnCooldown(SpellRegistry.QUICK_BULLET.get()),
                condition + " must reject Quick Bullet without paying the cast cost or firing");
    }

    private static boolean start(ServerPlayer player, int spellLevel) {
        return SpellRegistry.QUICK_BULLET.get().attemptInitiateCast(
                ItemStack.EMPTY, spellLevel, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
    }

    private static float fireOrdinaryShot(GameTestHelper helper, ServerPlayer player, ItemStack gun) {
        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(1));
        helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()).fired()
                        && GunItem.getMagazine(gun).isEmpty(),
                "The ordinary shot must fire and spend one round");
        return singleBulletDamage(helper, player);
    }

    private static float singleBulletDamage(GameTestHelper helper, ServerPlayer player) {
        var shots = bullets(player);
        helper.assertTrue(shots.size() == 1, "Expected one musket bullet, got " + shots.size());
        return shots.getFirst().resolveDamage();
    }

    private static void resetShot(ServerPlayer player) {
        bullets(player).forEach(Bullet::discard);
        FireDelayState.clear(player);
        new MagicManager().clearCooldowns(player);
        MagicData.getPlayerMagicData(player).setMana(MANA);
    }

    @SuppressWarnings("resource") // サーバーが管理するワールドを参照する。
    private static List<Bullet> bullets(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(8),
                bullet -> bullet.getOwner() == player);
    }

    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> verify) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "quick-bullet-test"));
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        level.addNewPlayer(player);
        try {
            // FakePlayer の追加だけでは、ログイン時の魔法設定の同期が行われない。
            SpellConfigManager.onDatapackSync(new OnDatapackSyncEvent(level.getServer().getPlayerList(), player));
            var data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            data.setMana(MANA);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            verify.accept(player);
            helper.succeed();
        } finally {
            bullets(player).forEach(Bullet::discard);
            player.discard();
        }
    }
}
