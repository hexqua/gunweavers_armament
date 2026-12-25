package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.GunShotPayload;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import jp.aquafactory.gunweaversarmament.spell.manabullet.ManaBulletSpell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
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
public final class ManaBulletGameTests {
    private static final String ASSORTIE = "artificesassortie";
    private static final int MANA = 40;

    private ManaBulletGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void gunShotPayloadPreservesRecoilAndDelay(GameTestHelper helper) {
        var sent = new GunShotPayload(4294967297L, 6, 32, 1.25f,
                new Vec2(0.5f, -0.25f), new Vec2(2, -1));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            GunShotPayload.STREAM_CODEC.encode(buffer, sent);
            var received = GunShotPayload.STREAM_CODEC.decode(buffer);
            helper.assertTrue(received.gunId() == sent.gunId() && received.slot() == sent.slot()
                            && received.duration() == sent.duration() && received.cuePitch() == sent.cuePitch()
                            && received.permanentRecoil().x == sent.permanentRecoil().x
                            && received.permanentRecoil().y == sent.permanentRecoil().y
                            && received.cameraRecoil().x == sent.cameraRecoil().x
                            && received.cameraRecoil().y == sent.cameraRecoil().y && !buffer.isReadable(),
                    "The gun shot payload must preserve the gun, timing, and both signed recoil offsets");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void manaBulletUsesOrdinaryFireWithoutAmmo(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var gun = new ItemStack(IronsArtificeItems.MUSKET.get());
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(0));
            player.getInventory().setItem(0, gun);
            assertCastFires(helper, player);
            helper.assertTrue(GunItem.getMagazine(gun).isEmpty(), "Mana Bullet must leave an empty magazine empty");
            helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()) == FireOutcome.FIRE_DELAY_ACTIVE,
                    "A Mana Bullet shot must start the gun's normal firing delay");
            FireDelayState.clear(player);
            helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()) == FireOutcome.EMPTY_MAGAZINE,
                    "The empty magazine exemption must end with the spell's shot");

            new MagicManager().clearCooldowns(player);
            helper.assertTrue(start(player), "A second cast must start on the empty gun");
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(1));
            assertFinishesWithOneBullet(helper, player);
            helper.assertTrue(GunItem.getMagazine(gun).count() == 1,
                    "A magazine change on the same gun must preserve the cast and the loaded round");
            FireDelayState.clear(player);
            helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()).fired()
                    && GunItem.getMagazine(gun).isEmpty(), "Ordinary fire must still consume one loaded round");
        });
    }

    @GameTest(template = "gametest/basic_floor")
    public static void ordinaryFireInterruptsManaBullet(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var gun = new ItemStack(IronsArtificeItems.MUSKET.get());
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(0));
            player.getInventory().setItem(0, gun);
            helper.assertTrue(start(player), "Mana Bullet must start with a ready gun");

            var data = MagicData.getPlayerMagicData(player);
            int before = bulletCount(player);
            helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()) == FireOutcome.EMPTY_MAGAZINE
                            && data.isCasting() && bulletCount(player) == before,
                    "An empty magazine must not interrupt Mana Bullet");

            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(1));
            helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()).fired()
                            && GunItem.getMagazine(gun).isEmpty() && FireDelayState.isActive(player, gun),
                    "Ordinary fire must shoot and consume the loaded round");
            helper.assertTrue(!data.isCasting() && data.getMana() == MANA
                            && !data.getPlayerCooldowns().isOnCooldown(spell()),
                    "Ordinary fire must interrupt the cast immediately without charging mana or cooldown");
            tickMagic(player);
            helper.assertTrue(bulletCount(player) == before + 1,
                    "The interrupted cast must not fire an additional bullet");
        });
    }

    @GameTest(template = "gametest/basic_floor")
    public static void manaBulletRejectsOrInterruptsUnavailableGun(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var data = MagicData.getPlayerMagicData(player);
            var gun = new ItemStack(IronsArtificeItems.MUSKET.get());
            helper.assertTrue(!start(player), "An empty main hand must reject the cast");
            player.getInventory().setItem(0, gun);
            FireDelayState.start(player, gun, 40, 1);
            helper.assertTrue(!start(player), "An active firing delay must reject the cast");
            FireDelayState.clear(player);
            ReloadState.start(gun, 40, 1, 1, null);
            helper.assertTrue(!start(player), "A reloading gun must reject the cast");
            ReloadState.remove(gun);

            helper.assertTrue(start(player), "The original gun must be eligible to start casting");
            expireCast(data);
            var replacement = gun.copy();
            player.getInventory().setItem(0, replacement);
            assertInterrupted(helper, player, "Replacing the gun with an identical stack on the final tick");
            player.getInventory().setItem(0, gun);

            helper.assertTrue(start(player), "A new cast must start after a swap cancellation");
            ReloadState.start(gun, 40, 1, 1, null);
            assertInterrupted(helper, player, "Starting a reload during casting");
            ReloadState.remove(gun);

            helper.assertTrue(start(player), "A new cast must start after a reload cancellation");
            FireDelayState.start(player, gun, 40, 1);
            expireCast(data);
            assertInterrupted(helper, player, "An active firing delay on the final tick");
        });
    }

    @GameTest(template = "gametest/basic_floor")
    public static void manaBulletUsesAssortieGunAndPreservesReserve(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ASSORTIE)) {
            helper.succeed();
            return;
        }
        withPlayer(helper, player -> {
            var gun = new ItemStack(BuiltInRegistries.ITEM.get(assortie("echowork_long_gun")));
            var modifier = new ItemStack(BuiltInRegistries.ITEM.get(assortie("enchanted_magazine_modifier")));
            var reserve = reserveComponent();
            modifier.set(reserve, 2);
            new GunContainer(gun).setItem(0, modifier);
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(0));
            player.getInventory().setItem(0, gun);
            assertCastFires(helper, player);
            helper.assertTrue(GunItem.getMagazine(gun).isEmpty()
                            && new GunContainer(gun).getItem(0).getOrDefault(reserve, 0) == 2,
                    "The spell must neither load the Assortie gun nor consume its reserve ammunition");

            FireDelayState.clear(player);
            new MagicManager().clearCooldowns(player);
            var imbuement = new ItemStack(BuiltInRegistries.ITEM.get(assortie("spell_imbuement_modifier")));
            new GunContainer(gun).setItem(0, imbuement);
            var data = MagicData.getPlayerMagicData(player);
            data.setMana(spell().getManaCost(1));
            helper.assertTrue(initiate(player), "Enough mana for the spell itself must allow the cast to start");
            expireCast(data);
            int before = bulletCount(player);
            tickMagic(player);
            helper.assertTrue(!data.isCasting() && data.getMana() == 0 && before == bulletCount(player)
                            && data.getPlayerCooldowns().isOnCooldown(spell()),
                    "Spell Imbuement may reject the shot after the ordinary cast cost is applied");
        });
    }

    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> verify) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "mana-bullet-test"));
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        // 他 MOD のログイン通信を発生させず、Spellbooks のワールド tick に参加させる。
        level.addNewPlayer(player);
        try {
            MagicData.getPlayerMagicData(player).setServerPlayer(player);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            verify.accept(player);
            helper.succeed();
        } finally {
            for (Bullet bullet : bullets(player)) {
                bullet.discard();
            }
            player.discard();
        }
    }

    private static ManaBulletSpell spell() {
        return SpellRegistry.MANA_BULLET.get();
    }

    private static boolean start(ServerPlayer player) {
        MagicData.getPlayerMagicData(player).setMana(MANA);
        return initiate(player);
    }

    private static boolean initiate(ServerPlayer player) {
        return spell().attemptInitiateCast(ItemStack.EMPTY, 1, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
    }

    private static void assertCastFires(GameTestHelper helper, ServerPlayer player) {
        helper.assertTrue(start(player), "Mana Bullet must start for a ready gun");
        assertFinishesWithOneBullet(helper, player);
    }

    private static void assertFinishesWithOneBullet(GameTestHelper helper, ServerPlayer player) {
        var data = MagicData.getPlayerMagicData(player);
        int before = bulletCount(player);
        expireCast(data);
        tickMagic(player);
        helper.assertTrue(bulletCount(player) == before + 1 && !data.isCasting()
                        && data.getMana() == MANA - spell().getManaCost(1)
                        && data.getPlayerCooldowns().isOnCooldown(spell()),
                "A completed cast must fire one musket round and apply the ordinary spell cost and cooldown");
    }

    private static void assertInterrupted(GameTestHelper helper, ServerPlayer player, String reason) {
        var data = MagicData.getPlayerMagicData(player);
        int before = bulletCount(player);
        tickMagic(player);
        helper.assertTrue(!data.isCasting() && bulletCount(player) == before && data.getMana() == MANA
                        && !data.getPlayerCooldowns().isOnCooldown(spell()),
                reason + " must interrupt before firing or paying the spell cost");
    }

    private static int bulletCount(ServerPlayer player) {
        return bullets(player).size();
    }

    private static List<Bullet> bullets(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(8),
                bullet -> bullet.getOwner() == player);
    }

    private static void expireCast(MagicData data) {
        while (data.getCastDurationRemaining() > 0) {
            data.handleCastDuration();
        }
    }

    private static void tickMagic(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
    }

    private static ResourceLocation assortie(String path) {
        return ResourceLocation.fromNamespaceAndPath(ASSORTIE, path);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Integer> reserveComponent() {
        return (DataComponentType<Integer>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(assortie("enchanted_magazine_ammo"));
    }
}
