package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.Value;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.HitEntityAccumulator;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.modifier.on_hit_handlers.ChainLightningOnHit;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.MagicRegistry;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class SparkChainGameTests {
    private static final int MANA = 100;

    private SparkChainGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void sparkChainTooltipCountsEquippedCores(GameTestHelper helper) {
        var spell = SpellRegistry.SPARK_CHAIN.get();
        int[] expected = {1, 1, 2, 2, 3};
        for (int level = 1; level <= expected.length; level++) {
            assertTooltip(helper, null, level, 25, expected[level - 1]);
        }
        withPlayer(helper, player -> {
            assertTooltip(helper, player, 1, 25, 1);
            var gun = equip(player, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 1);
            assertTooltip(helper, player, 1, 25, 1);
            addCore(gun, 0);
            assertTooltip(helper, player, 1, 40, 3);
            addCore(gun, 1);
            assertTooltip(helper, player, 1, 40, 5);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.SPELL_POWER)).setBaseValue(2);
            assertTooltip(helper, player, 1, 40, 5);
            assertTooltip(helper, player, 3, 40, 7);
            helper.assertValueEqual(spell.getManaCost(5), 90, "Level five mana cost");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void sparkChainSubstitutesOnlyTheSpellShot(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var gun = equip(player, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 0);
            addCore(gun, 0);
            helper.assertTrue(!start(player, 1), "An empty magazine must reject Spark Chain");
            setRounds(gun, 1);
            FireDelayState.start(player, gun, 40, 1);
            helper.assertTrue(!start(player, 1), "An active fire delay must reject Spark Chain");
            FireDelayState.clear(player);

            helper.assertTrue(start(player, 1), "A loaded gun must allow the cast");
            helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()).fired(),
                    "Ordinary fire must be allowed while casting Spark Chain");
            var data = MagicData.getPlayerMagicData(player);
            var ordinary = bullets(player).getFirst();
            helper.assertTrue(!data.isCasting()
                            && !data.getPlayerCooldowns().isOnCooldown(SpellRegistry.SPARK_CHAIN.get()),
                    "Ordinary fire must cancel without starting the spell's cooldown");
            helper.assertValueEqual(data.getMana(), (float) MANA, "Mana after cancelling with ordinary fire");
            helper.assertTrue(ordinary.getProfile().peek(ShotComponents.ON_HIT).all().stream()
                            .anyMatch(ChainLightningOnHit.class::isInstance),
                    "Ordinary fire must keep Artifice's lightning");
            ordinary.discard();

            FireDelayState.clear(player);
            setRounds(gun, 1);
            var enchanted = cast(helper, player, 1).getFirst();
            helper.assertTrue(GunItem.getMagazine(gun).isEmpty() && FireDelayState.isActive(player, gun)
                            && data.getMana() == MANA - 30
                            && data.getPlayerCooldowns().isOnCooldown(SpellRegistry.SPARK_CHAIN.get()),
                    "Spark Chain must pay normal ammo, mana, fire delay and spell cooldown");
            var effects = enchanted.getProfile().peek(ShotComponents.ON_HIT).all();
            helper.assertTrue(effects.size() == 1 && effects.stream().noneMatch(ChainLightningOnHit.class::isInstance)
                            && new GunContainer(gun).getItem(0).is(IronsArtificeItems.CHAIN_LIGHTNING.get()),
                    "Only the spell's hit handler must be on the enchanted projectile");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void sparkChainReturnsWithHalfDamageAndStopsWithoutLiveTargets(GameTestHelper helper) {
        withPlayer(helper, player -> {
            equip(player, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 1);
            var bullet = cast(helper, player, 5).getFirst();
            var direct = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
            var neighbor = helper.spawn(EntityType.PIG, new BlockPos(3, 2, 2));
            try {
                var type = helper.getLevel().registryAccess().holderOrThrow(MagicRegistry.SPARK_CHAIN);
                helper.assertTrue(type.is(DamageTypeTags.BYPASSES_COOLDOWN)
                                && type.is(DamageTypeTags.BYPASSES_ARMOR) && type.is(DamageTypeTags.WITCH_RESISTANT_TO),
                        "The spell's dedicated damage type must carry all three tags");
                Objects.requireNonNull(neighbor.getAttribute(Attributes.ARMOR)).setBaseValue(20);
                direct.hurt(helper.getLevel().damageSources().generic(), 4);
                strike(helper, bullet, direct, 8);
                assertHealth(helper, direct, 5, "The return arc must bypass the direct hit's cooldown");
                assertHealth(helper, neighbor, 7.5F, "The first arc and third arc must bypass the neighbor's armor");

                neighbor.discard();
                strike(helper, bullet, direct, 8);
                assertHealth(helper, direct, 5, "An empty set of first targets must stop the discharge");
            } finally {
                direct.discard();
                neighbor.discard();
            }

            var nextDirect = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
            var liveWitch = helper.spawn(EntityType.WITCH, new BlockPos(3, 2, 2));
            try {
                nextDirect.hurt(helper.getLevel().damageSources().generic(), nextDirect.getMaxHealth());
                strike(helper, bullet, nextDirect, 8);
                assertHealth(helper, liveWitch, liveWitch.getMaxHealth() - 0.3F,
                        "The witch must resist the initial two damage and cannot return its arc to a dead target");
            } finally {
                nextDirect.discard();
                liveWitch.discard();
            }
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void sparkChainGivesEachPelletItsOwnChainCount(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var gun = equip(player, IronsArtificeItems.BLUNDERBUSS.get().getDefaultInstance(), 1);
            addCore(gun, 0);
            var pellets = cast(helper, player, 1);
            helper.assertTrue(pellets.size() > 1, "The blunderbuss must produce multiple spell projectiles");
            var direct = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
            var neighbor = helper.spawn(EntityType.PIG, new BlockPos(3, 2, 2));
            try {
                strike(helper, pellets.get(0), direct, 5);
                strike(helper, pellets.get(1), direct, 5);
                assertHealth(helper, direct, 8, "Each pellet must return once at half of its forty percent damage");
                assertHealth(helper, neighbor, 5, "Each pellet must independently arc at forty percent then a quarter of that");
            } finally {
                direct.discard();
                neighbor.discard();
            }
        });
        helper.succeed();
    }

    private static void assertTooltip(GameTestHelper helper, @Nullable ServerPlayer player, int level, int damage, int count) {
        var lines = SpellRegistry.SPARK_CHAIN.get().getUniqueInfo(level, player);
        helper.assertValueEqual(((TranslatableContents) lines.get(1).getContents()).getArgs()[0], damage,
                "Chain damage percent at level " + level);
        helper.assertValueEqual(((TranslatableContents) lines.get(2).getContents()).getArgs()[0], count,
                "Chain limit at level " + level);
    }

    private static void assertHealth(GameTestHelper helper, LivingEntity entity, float expected, String reason) {
        helper.assertTrue(Math.abs(entity.getHealth() - expected) < 0.001F,
                reason + ": expected " + expected + ", got " + entity.getHealth());
    }

    private static void strike(GameTestHelper helper, Bullet bullet, LivingEntity target, double resolvedDamage) {
        bullet.setPos(target.getBoundingBox().getCenter());
        bullet.setDeltaMovement(0, 0, 2);
        var profile = bullet.getProfile();
        profile.components().set(ShotComponents.DAMAGE,
                Value.of(resolvedDamage * Math.max(1, profile.value(ShotComponents.PROJECTILE_COUNT))));
        var accumulator = new HitEntityAccumulator();
        accumulator.add(target);
        var hit = new EntityHitResult(target, target.getBoundingBox().getCenter());
        for (var effect : profile.peek(ShotComponents.ON_HIT).all()) {
            effect.onHit(helper.getLevel(), bullet, hit, accumulator);
        }
    }

    private static void addCore(ItemStack gun, int slot) {
        new GunContainer(gun).setItem(slot, IronsArtificeItems.CHAIN_LIGHTNING.get().getDefaultInstance());
    }

    private static ItemStack equip(ServerPlayer player, ItemStack gun, int rounds) {
        player.getInventory().setItem(0, gun);
        setRounds(gun, rounds);
        return gun;
    }

    private static void setRounds(ItemStack gun, int rounds) {
        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(rounds));
    }

    private static boolean start(ServerPlayer player, int spellLevel) {
        return SpellRegistry.SPARK_CHAIN.get().attemptInitiateCast(
                ItemStack.EMPTY, spellLevel, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
    }

    private static List<Bullet> cast(GameTestHelper helper, ServerPlayer player, int spellLevel) {
        var data = MagicData.getPlayerMagicData(player);
        helper.assertTrue(start(player, spellLevel) && data.getCastDurationRemaining() == 20,
                "Spark Chain must start a twenty-tick cast");
        while (data.getCastDurationRemaining() > 0) {
            data.handleCastDuration();
        }
        NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
        helper.assertTrue(!data.isCasting() && SpellRegistry.SPARK_CHAIN.get().getSpellCooldown() == 160,
                "Spark Chain must complete and retain an eight-second cooldown");
        return bullets(player);
    }

    private static List<Bullet> bullets(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(8),
                bullet -> bullet.getOwner() == player);
    }

    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> verify) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "spark-chain-test"));
        var position = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0, 0);
        level.addNewPlayer(player);
        try {
            SpellConfigManager.onDatapackSync(new OnDatapackSyncEvent(level.getServer().getPlayerList(), player));
            var data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            data.setMana(MANA);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            verify.accept(player);
        } finally {
            bullets(player).forEach(Bullet::discard);
            player.discard();
        }
    }
}
