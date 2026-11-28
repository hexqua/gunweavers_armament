package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.entity.SoulfireCoin;
import io.redspace.irons_artifice.registry.IronsArtificeEntities;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class RiggedSoulGameTests {
    private static final int MANA = 220;
    private static final float HEAD_YAW = 170.0F;
    private static final double ANGLE_EPSILON = 0.01;

    private RiggedSoulGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void riggedSoulCastsWithoutAGunAndUsesFinalPower(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "rigged-soul-test"));
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        level.addNewPlayer(player);
        try {
            SpellConfigManager.onDatapackSync(new OnDatapackSyncEvent(level.getServer().getPlayerList(), player));
            var data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MAX_MANA)).setBaseValue(MANA);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            data.setMana(99);
            helper.assertTrue(!start(player, 1), "Rigged Soul must reject a cast below its 100-mana cost");
            new MagicManager().tick(level);
            helper.assertTrue(!data.isCasting() && data.getMana() == 99 && coins(player).isEmpty()
                            && !data.getPlayerCooldowns().isOnCooldown(SpellRegistry.RIGGED_SOUL.get()),
                    "A rejected Rigged Soul cast must leave the mana, cooldown and coin count unchanged");

            assertCast(helper, player, 1, 100, 1, 90.0F, 15.0);
            assertCast(helper, player, 2, 140, 2, 0.0F, 35.0);
            assertCast(helper, player, 3, 180, 3, -90.0F, 55.0);

            var spellPower = Objects.requireNonNull(player.getAttribute(AttributeRegistry.SPELL_POWER));
            spellPower.setBaseValue(0.8);
            assertCast(helper, player, 2, 140, 1, 0.0F, 35.0);
            spellPower.setBaseValue(4.0);
            assertCast(helper, player, 3, 180, 8, 0.0F, 35.0);
            helper.succeed();
        } finally {
            coins(player).forEach(SoulfireCoin::discard);
            player.discard();
        }
    }

    private static void assertCast(GameTestHelper helper, ServerPlayer player, int spellLevel, int manaCost,
                                   int expectedCount, float pitch, double expectedElevation) {
        var magic = new MagicManager();
        var spell = SpellRegistry.RIGGED_SOUL.get();
        var data = MagicData.getPlayerMagicData(player);
        magic.clearCooldowns(player);
        data.setMana(MANA);
        player.setYHeadRot(HEAD_YAW);
        player.setXRot(pitch);
        helper.assertTrue(player.getMainHandItem().isEmpty() && start(player, spellLevel)
                        && data.getCastType() == CastType.INSTANT && data.getCastDurationRemaining() == 0,
                "Rigged Soul must start an instant cast without a gun at level " + spellLevel);

        magic.tick(player.serverLevel());
        helper.assertTrue(!data.isCasting() && data.getMana() == MANA - manaCost
                        && spell.getSpellCooldown() == 160 && data.getPlayerCooldowns().isOnCooldown(spell),
                "Rigged Soul must spend " + manaCost + " mana and start its eight-second cooldown on the first casting tick");

        var coins = coins(player);
        helper.assertTrue(coins.size() == expectedCount,
                "Expected " + expectedCount + " coins at power " + spell.getSpellPower(spellLevel, player)
                        + ", got " + coins.size());
        var tooltip = spell.getUniqueInfo(spellLevel, player).getFirst().getContents();
        helper.assertTrue(tooltip instanceof TranslatableContents text
                        && text.getKey().equals("ui.gunweaversarmament.tooltip.coin_count")
                        && Integer.valueOf(expectedCount).equals(text.getArgs()[0]),
                "Rigged Soul's tooltip must show the number of coins it spawns");
        assertLaunch(helper, coins, player.getEyePosition(), expectedElevation);
        coins.forEach(SoulfireCoin::discard);
    }

    private static void assertLaunch(GameTestHelper helper, List<SoulfireCoin> coins, Vec3 origin,
                                     double expectedElevation) {
        for (var coin : coins) {
            var velocity = coin.getDeltaMovement();
            double elevation = Math.toDegrees(Math.atan2(velocity.y, velocity.horizontalDistance()));
            helper.assertTrue(coin.getType() == IronsArtificeEntities.SOUL.get() && coin.position().equals(origin),
                    "Rigged Soul must spawn Artifice's standard coin at the player's eye position");
            helper.assertTrue(Math.abs(velocity.length() - 1.10) < 0.001
                            && Math.abs(elevation - expectedElevation) <= 5.0 + ANGLE_EPSILON,
                    "Unexpected launch speed or elevation: " + velocity + ", " + elevation + " degrees");
        }

        // ブレで隣の方向と入れ替わることがあるため、角度順に範囲を照合する。
        var offsets = coins.stream().map(SoulfireCoin::getDeltaMovement)
                .map(velocity -> Mth.wrapDegrees(Math.toDegrees(Math.atan2(-velocity.x, velocity.z)) - HEAD_YAW))
                .sorted().toList();
        for (int i = 0; i < offsets.size(); i++) {
            double expectedYaw = offsets.size() == 1 ? 0.0 : -30.0 + 60.0 * i / (offsets.size() - 1);
            helper.assertTrue(Math.abs(offsets.get(i) - expectedYaw) <= 10.0 + ANGLE_EPSILON,
                    "Coin " + i + " yaw must be within ten degrees of " + expectedYaw + ", got " + offsets.get(i));
        }
    }

    private static boolean start(ServerPlayer player, int spellLevel) {
        return SpellRegistry.RIGGED_SOUL.get().attemptInitiateCast(
                ItemStack.EMPTY, spellLevel, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
    }

    private static List<SoulfireCoin> coins(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(SoulfireCoin.class,
                AABB.ofSize(player.getEyePosition(), 2, 2, 2));
    }
}
