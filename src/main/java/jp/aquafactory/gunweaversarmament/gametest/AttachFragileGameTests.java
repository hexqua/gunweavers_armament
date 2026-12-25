package jp.aquafactory.gunweaversarmament.gametest;

import com.ironsspellbullet.component.SpellChamberData;
import com.ironsspellbullet.event.GunplayEvents;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.redspace.irons_artifice.advancement.ShotRecord;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.Value;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.HitEntityAccumulator;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.modifier.on_hit_handlers.FrozenShrapnelOnHit;
import io.redspace.irons_artifice.registry.IronsArtificeEntities;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.FragileSpotPayload;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import jp.aquafactory.gunweaversarmament.spell.attachfragile.FragileSpotHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class AttachFragileGameTests {
    private static final int MANA = 100;

    private AttachFragileGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void fragileCastGuards(GameTestHelper helper) {
        GunSpellTestHelper.withPlayer(helper, MANA, player -> {
            var gun = equip(player, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 1);
            var data = MagicData.getPlayerMagicData(player);
            FireDelayState.start(player, gun, 40, 1);
            helper.assertTrue(!start(player, 1), "Fire delay must reject casting");
            FireDelayState.clear(player);
            helper.assertTrue(start(player, 1), "Expected initial cast");
            player.getInventory().setItem(0, gun.copy());
            tick(player);
            helper.assertTrue(!data.isCasting(), "Swapping guns must cancel casting");
            player.getInventory().setItem(0, gun);
            helper.assertTrue(start(player, 1), "Expected second cast");
            ReloadState.start(gun, 40, 1, 1, null);
            tick(player);
            ReloadState.remove(gun);
            helper.assertTrue(!data.isCasting() && GunSpellTestHelper.bullets(player).isEmpty(), "Reload must cancel without firing");
            helper.assertTrue(start(player, 1) && GunplayManager.tryFire(player, player.getLookAngle()).fired(),
                    "Ordinary shots must be allowed");
            helper.assertTrue(!data.isCasting() && data.getMana() == MANA && GunItem.getMagazine(gun).isEmpty()
                    && GunSpellTestHelper.bullets(player).size() == 1, "Ordinary shot must interrupt without consuming mana");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void singleFragilePellet(GameTestHelper helper) {
        GunSpellTestHelper.withPlayer(helper, MANA, player -> {
            var gun = equip(player, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 0);
            var container = new GunContainer(gun);
            container.setItem(0, IronsArtificeItems.SCATTERSHOT.get().getDefaultInstance());
            container.setItem(1, IronsArtificeItems.FROZEN_JACKET.get().getDefaultInstance());
            var ordinary = GunplayManager.compose(player, ((GunItem) gun.getItem()).getGun(), gun);
            double count = ordinary.value(ShotComponents.PROJECTILE_COUNT);
            helper.assertTrue(count > 1 && ordinary.peek(ShotComponents.ON_HIT).all().stream()
                    .anyMatch(FrozenShrapnelOnHit.class::isInstance), "Expected scatter and shrapnel before cast");
            var shots = cast(helper, player, 2);
            helper.assertTrue(shots.size() == 1 && GunItem.getMagazine(gun).isEmpty()
                    && FireDelayState.isActive(player, gun), "Expected one free shot and normal delay");
            var bullet = shots.getFirst();
            bullet.setDeltaMovement(0, 0, 2);
            helper.assertTrue(Math.abs(bullet.resolveDamage() - ordinary.value(ShotComponents.DAMAGE) / count) < 0.001,
                    "Expected one pellet worth of damage");
            helper.assertTrue(bullet.getProfile().peek(ShotComponents.ON_HIT).all().stream()
                    .noneMatch(FrozenShrapnelOnHit.class::isInstance), "Shrapnel must not inherit the mark");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void fragileDirectDamageAndRotation(GameTestHelper helper) {
        GunSpellTestHelper.withPlayer(helper, MANA, player -> {
            var gun = equip(player, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 1);
            var mark = cast(helper, player, 1).getFirst();
            var target = helper.spawn(EntityType.COW, new BlockPos(2, 2, 2));
            target.yBodyRot = 0;
            Vec3 front = new Vec3(0, 0, 2);
            strike(helper, mark, target, front, 0);
            var spot = Objects.requireNonNull(FragileSpotHandler.active(target));
            helper.assertTrue(Math.abs(spot.offset().z + target.getBbWidth() / 2) < 0.001,
                    "Inflated hit must project onto the body");
            helper.assertValueEqual(GunItem.getMagazine(gun).count(), 1, "Loaded ammo after free cast");
            GunSpellTestHelper.withPlayer(helper, MANA, other -> {
                equip(other, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 1);
                helper.assertTrue(GunplayManager.tryFire(other, other.getLookAngle()).fired(), "Expected regular shot");
                var normal = GunSpellTestHelper.bullets(other).getFirst();
                float boosted = 2 * spot.multiplier();
                helper.assertTrue(boosted > 2, "Expected positive bonus");
                checkDamage(helper, normal, target, front, 0.44, boosted);
                checkDamage(helper, normal, target, front, 0.46, 2);
                target.setPos(target.position().add(0.5, 0, 0));
                target.yBodyRot = 90;
                checkDamage(helper, normal, target, new Vec3(-2, 0, 0), 0, boosted);
                target.yBodyRot = 180;
                checkDamage(helper, normal, target, front, 0, 2);
                checkDamage(helper, normal, target, front.reverse(), 0, boosted);
                checkDamage(helper, mark, target, front.reverse(), 0, boosted);
                strike(helper, mark, target, front, 0);
                checkDamage(helper, normal, target, front.reverse(), 0, 2);
                checkDamage(helper, normal, target, front, 0, boosted);
                if (ModList.get().isLoaded("irons_spell_bullet")) {
                    SpellbulletTests.checkMagicRound(helper, normal, target, front);
                }
            });
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor", timeoutTicks = 430)
    public static void fragileLifetimeAndExclusions(GameTestHelper helper) {
        var target = helper.spawn(EntityType.COW, new BlockPos(2, 2, 2));
        target.setNoAi(true);
        target.setNoGravity(true);
        GunSpellTestHelper.withPlayer(helper, MANA, player -> {
            equip(player, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 0);
            var mark = cast(helper, player, 1).getFirst();
            var dummy = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 2, 2));
            var neighbor = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 3));
            var hits = new HitEntityAccumulator();
            hits.add(neighbor);
            for (var entity : List.of(player, dummy, target)) {
                for (var effect : mark.getProfile().peek(ShotComponents.ON_HIT).all()) {
                    effect.onHit(helper.getLevel(), mark, new EntityHitResult(entity), hits);
                }
            }
            helper.assertTrue(FragileSpotHandler.active(player) == null && FragileSpotHandler.active(dummy) == null
                    && FragileSpotHandler.active(neighbor) == null, "Excluded and indirect hits must not be marked");
        });
        helper.runAfterDelay(399, () -> helper.assertTrue(FragileSpotHandler.active(target) != null,
                "Mark must remain through tick 399"));
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(FragileSpotHandler.active(target) == null, "Mark must expire at tick 400");
            helper.succeed();
        });
    }

    @GameTest(template = "gametest/basic_floor")
    public static void fragilePiercingAndSync(GameTestHelper helper) {
        GunSpellTestHelper.withPlayer(helper, MANA, player -> {
            equip(player, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 1);
            var profile = cast(helper, player, 1).getFirst().getProfile().deepCopy();
            profile.components().set(ShotComponents.PIERCING, Value.of(1));
            profile.components().set(ShotComponents.DAMAGE, Value.of(1));
            var bullet = new TestBullet(helper);
            bullet.setOwner(player);
            bullet.applyProfile(profile);
            bullet.setDeltaMovement(0, 0, 2);
            var first = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
            var second = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 3));
            bullet.setPos(first.position().add(0, 0, -1));
            for (var target : List.of(first, second)) {
                var point = target.getBoundingBox().getCenter().add(0, 0, -0.75);
                bullet.hit(new EntityHitResult(target, point));
                var spot = Objects.requireNonNull(FragileSpotHandler.active(target));
                var sent = new FragileSpotPayload(target.getId(), spot.offset(), spot.start(), spot.end());
                var buffer = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    FragileSpotPayload.STREAM_CODEC.encode(buffer, sent);
                    helper.assertTrue(sent.equals(FragileSpotPayload.STREAM_CODEC.decode(buffer)) && !buffer.isReadable(),
                            "Tracking payload must preserve target, local offset and lifetime");
                } finally {
                    buffer.release();
                }
            }
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void fragileFeedbackPerShot(GameTestHelper helper) {
        var shooter = new ListeningPlayer(helper);
        var target = helper.spawn(EntityType.COW, new BlockPos(2, 2, 2));
        target.setNoAi(true);
        target.setNoGravity(true);
        target.yBodyRot = 0;
        var front = new Vec3(0, 0, 2);
        GunSpellTestHelper.withPlayer(helper, MANA, caster -> {
            equip(caster, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 1);
            strike(helper, cast(helper, caster, 1).getFirst(), target, front, 0);
        });
        float boosted = 2 * Objects.requireNonNull(FragileSpotHandler.active(target)).multiplier();
        var gun = equip(shooter, IronsArtificeItems.MUSKET.get().getDefaultInstance(), 1);
        var normal = new TestBullet(helper);
        normal.setOwner(shooter);
        normal.applyProfile(GunplayManager.compose(shooter, ((GunItem) gun.getItem()).getGun(), gun));
        var first = ShotRecord.of(UUID.randomUUID(), true);
        normal.setShotRecord(first);
        checkDamage(helper, normal, target, front, 0.5, 2);
        helper.assertValueEqual(shooter.sounds, 0, "Ordinary hit sound count");
        checkDamage(helper, normal, target, front, 0, boosted);
        checkDamage(helper, normal, target, front, 0, boosted);
        helper.assertValueEqual(shooter.sounds, 1, "Same-shot pellets must share one sound");
        normal.setShotRecord(ShotRecord.of(UUID.randomUUID(), false));
        checkDamage(helper, normal, target, front, 0, boosted);
        helper.assertValueEqual(shooter.sounds, 2, "A separate shot in the same tick must notify");
        normal.setShotRecord(first.child(false));
        helper.runAfterDelay(1, () -> {
            target.yBodyRot = 0;
            checkDamage(helper, normal, target, front, 0, boosted);
            helper.assertValueEqual(shooter.sounds, 2, "Delayed pellet must not repeat the first shot's sound");
            shooter.discard();
            helper.succeed();
        });
    }

    private static final class ListeningPlayer extends FakePlayer {
        private int sounds;

        ListeningPlayer(GameTestHelper helper) {
            super(helper.getLevel(), new GameProfile(UUID.randomUUID(), "fragile-shot"));
        }

        @Override
        public void playNotifySound(@NotNull SoundEvent sound, @NotNull SoundSource source, float volume, float pitch) {
            if (sound == SoundRegistry.HIT_FRAGILE.get() && source == SoundSource.PLAYERS) {
                sounds++;
            }
        }
    }

    private static void checkDamage(GameTestHelper helper, Bullet source, LivingEntity target, Vec3 direction,
                                    double offset, float expected) {
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        strike(helper, source, target, direction, offset);
        float damage = target.getMaxHealth() - target.getHealth();
        helper.assertTrue(Math.abs(damage - expected) < 0.001, "Damage at yaw " + target.yBodyRot
                + " offset " + offset + " expected " + expected + " got " + damage);
    }

    private static void strike(GameTestHelper helper, Bullet source, LivingEntity target, Vec3 direction, double offset) {
        var shot = new TestBullet(helper);
        shot.setOwner(source.getOwner());
        var record = source.getShotRecord();
        if (record != null) {
            shot.setShotRecord(record);
        }
        var profile = source.getProfile().deepCopy();
        profile.components().set(ShotComponents.DAMAGE, Value.of(2));
        profile.components().set(ShotComponents.KNOCKBACK, Value.of(0));
        shot.applyProfile(profile);
        shot.setDeltaMovement(direction);
        var impact = target.getBoundingBox().getCenter().add(0, offset, 0)
                .subtract(direction.normalize().scale(target.getBbWidth() / 2 + 0.25));
        shot.setPos(impact.subtract(direction));
        shot.hit(new EntityHitResult(target, impact));
    }

    private static final class SpellbulletTests {
        static void checkMagicRound(GameTestHelper helper, Bullet bullet, LivingEntity target, Vec3 direction) {
            var heal = io.redspace.ironsspellbooks.api.registry.SpellRegistry.HEAL_SPELL.get();
            bullet.getProfile().components().set(GunplayEvents.SHOT_SPELL,
                    new SpellChamberData.SpellSlotEntry(heal.getSpellResource().toString(), 1));
            checkDamage(helper, bullet, target, direction, 0, 0);
        }
    }

    private static final class TestBullet extends Bullet {
        TestBullet(GameTestHelper helper) {
            super(IronsArtificeEntities.BULLET.get(), helper.getLevel());
        }

        void hit(EntityHitResult hit) {
            onHit(hit);
        }
    }

    private static void tick(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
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
        return SpellRegistry.ATTACH_FRAGILE.get().attemptInitiateCast(
                ItemStack.EMPTY, spellLevel, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
    }

    private static List<Bullet> cast(GameTestHelper helper, ServerPlayer player, int spellLevel) {
        var data = MagicData.getPlayerMagicData(player);
        helper.assertTrue(start(player, spellLevel) && data.getCastDurationRemaining() == 20,
                "Attach Fragile must start a twenty-tick cast");
        while (data.getCastDurationRemaining() > 0) {
            data.handleCastDuration();
        }
        tick(player);
        helper.assertTrue(!data.isCasting() && SpellRegistry.ATTACH_FRAGILE.get().getSpellCooldown() == 600,
                "Attach Fragile must complete and retain a thirty-second cooldown");
        return GunSpellTestHelper.bullets(player);
    }
}
