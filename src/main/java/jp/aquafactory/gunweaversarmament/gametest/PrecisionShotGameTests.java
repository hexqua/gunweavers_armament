package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.api.ComposeShotEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.entity.Bullet;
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
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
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
public final class PrecisionShotGameTests {
    private static final int MANA = 100;

    private PrecisionShotGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void precisionShotConsumesAmmoAndRespectsReadiness(GameTestHelper helper) {
        withPlayer(helper, player -> {
            assertRejected(helper, player, ItemStack.EMPTY, 0, "An empty main hand");
            var gun = new ItemStack(IronsArtificeItems.MUSKET.get());
            player.getInventory().setItem(0, gun);
            setRounds(gun, 0);
            assertRejected(helper, player, gun, 0, "An empty magazine");

            setRounds(gun, 1);
            ReloadState.start(gun, 40, 1, 1, null);
            assertRejected(helper, player, gun, 1, "A reloading gun");
            ReloadState.remove(gun);
            FireDelayState.start(player, gun, 40, 1);
            assertRejected(helper, player, gun, 1, "An active firing delay");
            FireDelayState.clear(player);

            helper.assertTrue(start(player, 1), "A loaded gun must allow Precision Shot to start");
            setRounds(gun, 0);
            tickMagic(player);
            assertNoCost(helper, player, gun, 0, "An empty magazine at the casting tick");

            var tooltip = SpellRegistry.PRECISION_SHOT.get().getUniqueInfo(1, player);
            helper.assertTrue(tooltip.get(1).getContents() instanceof TranslatableContents bonus
                            && bonus.getArgs()[0].equals("100")
                            && tooltip.get(2).getContents() instanceof TranslatableContents limit
                            && limit.getArgs()[0].equals("0.1"),
                    "Level one must show 100 percent spread and the 0.1 floor");
            setRounds(gun, 2);
            cast(helper, player, 1, 25);
            helper.assertTrue(GunItem.getMagazine(gun).count() == 1 && bullets(player).size() == 1
                            && FireDelayState.isActive(player, gun),
                    "Precision Shot must spend one round, fire once and start the gun's normal delay");
            FireDelayState.clear(player);
            helper.assertTrue(!start(player, 1) && GunItem.getMagazine(gun).count() == 1
                            && bullets(player).size() == 1 && MagicData.getPlayerMagicData(player).getMana() == MANA - 25,
                    "The spell cooldown must block a second shot with a ready gun");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void precisionShotIgnoresPenaltiesAndAppliesProjectileFloor(GameTestHelper helper) {
        assertSpread(helper, false, false, 2, 1, 0.8);
        assertSpread(helper, false, true, 2, 1, 0.5336);
        assertSpread(helper, false, false, 2, 2, 0);
        assertSpread(helper, true, false, 2, 2, 0.1);
        assertSpread(helper, true, true, 0.075, 2, 0.075 * 0.667);
        assertSpread(helper, true, false, 0, 2, 0);
        helper.succeed();
    }

    private static void assertSpread(GameTestHelper helper, boolean multiple, boolean crouching, double baseSpread,
                                     double spellPowerAttribute, double expectedSpread) {
        withPlayer(helper, player -> {
            var gun = new ItemStack(multiple ? IronsArtificeItems.BLUNDERBUSS.get() : IronsArtificeItems.MUSKET.get());
            setRounds(gun, 2);
            player.getInventory().setItem(0, gun);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.SPELL_POWER)).setBaseValue(spellPowerAttribute);
            player.setShiftKeyDown(crouching);
            player.setPose(crouching ? Pose.CROUCHING : Pose.STANDING);
            player.setOnGround(false);
            player.xOld = player.getX() - 1;
            Consumer<ComposeShotEvent> setSpread = event -> {
                if (event.getEntity() == player) {
                    var profile = event.getShotProfile();
                    profile.remove(ShotComponents.SPREAD);
                    profile.modifyValue(ShotComponents.SPREAD, new ValueModifier(baseSpread, ValueModifier.Operation.ADD));
                }
            };
            List<Vec3> shotDirections = new ArrayList<>();
            List<Float> precisionSpreads = new ArrayList<>();
            Consumer<GunShootEvent.Pre> observeShot = event -> {
                if (event.getEntity() == player) {
                    var profile = event.getShotProfile();
                    shotDirections.add(event.getDirection().normalize());
                    precisionSpreads.add(GunweavingShot.precisionSpread(player, profile));
                    helper.assertTrue(GunplayManager.getSpreadForEntity(profile, player) > expectedSpread,
                            "The airborne and movement fixture must yield a larger ordinary spread");
                }
            };
            NeoForge.EVENT_BUS.addListener(setSpread);
            NeoForge.EVENT_BUS.addListener(observeShot);
            try {
                cast(helper, player, 5, 65);
                helper.assertTrue(precisionSpreads.size() == 1 && precisionSpreads.getFirst() != null
                                && Math.abs(precisionSpreads.getFirst() - expectedSpread) < 0.00001,
                        "Unexpected Precision Shot spread: expected " + expectedSpread + ", got " + precisionSpreads);
                var precision = bullets(player);
                helper.assertTrue((multiple ? precision.size() > 1 : precision.size() == 1)
                                && precision.stream().allMatch(bullet -> bullet.getGravity() == 0),
                        "Precision Shot must fire the gun's projectiles with zero gravity");
                if (expectedSpread == 0) {
                    helper.assertTrue(precision.stream().allMatch(bullet ->
                                    bullet.getDeltaMovement().normalize().distanceToSqr(shotDirections.getFirst()) < 1e-12),
                            "A zero-spread shot must follow the shot direction exactly");
                }
                precision.forEach(Bullet::discard);
                FireDelayState.clear(player);
                helper.assertTrue(GunplayManager.tryFire(player, player.getLookAngle()).fired()
                                && !bullets(player).isEmpty() && bullets(player).stream().allMatch(bullet -> bullet.getGravity() > 0),
                        "An ordinary follow-up shot must restore the gun's gravity");
                helper.assertTrue(precisionSpreads.size() == 2 && precisionSpreads.getLast() == null,
                        "An ordinary follow-up shot must use Artifice's own spread");
            } finally {
                NeoForge.EVENT_BUS.unregister(observeShot);
                NeoForge.EVENT_BUS.unregister(setSpread);
            }
        });
    }

    @GameTest(template = "gametest/basic_floor")
    public static void precisionShotConsumesAssortieReserve(GameTestHelper helper) {
        if (ModList.get().isLoaded("artificesassortie")) {
            withPlayer(helper, player -> {
                var gun = new ItemStack(BuiltInRegistries.ITEM.get(assortie("echowork_long_gun")));
                var modifier = new ItemStack(BuiltInRegistries.ITEM.get(assortie("enchanted_magazine_modifier")));
                var reserve = reserveComponent();
                modifier.set(reserve, 2);
                new GunContainer(gun).setItem(0, modifier);
                setRounds(gun, 0);
                player.getInventory().setItem(0, gun);
                cast(helper, player, 1, 25);
                helper.assertTrue(GunItem.getMagazine(gun).isEmpty() && bullets(player).size() == 1
                                && new GunContainer(gun).getItem(0).getOrDefault(reserve, 0) == 1,
                        "Precision Shot must fire using exactly one Assortie reserve round");
            });
        }
        helper.succeed();
    }

    private static void assertRejected(GameTestHelper helper, ServerPlayer player, ItemStack gun, int rounds,
                                       String reason) {
        helper.assertTrue(!start(player, 1), reason + " must block Precision Shot");
        assertNoCost(helper, player, gun, rounds, reason);
    }

    private static void assertNoCost(GameTestHelper helper, ServerPlayer player, ItemStack gun, int rounds,
                                     String reason) {
        var data = MagicData.getPlayerMagicData(player);
        helper.assertTrue(!data.isCasting() && data.getMana() == MANA && bullets(player).isEmpty()
                        && !data.getPlayerCooldowns().isOnCooldown(SpellRegistry.PRECISION_SHOT.get())
                        && (gun.isEmpty() || GunItem.getMagazine(gun).count() == rounds),
                reason + " must preserve mana, cooldown, ammo and projectile count");
    }

    private static void cast(GameTestHelper helper, ServerPlayer player, int level, int manaCost) {
        var data = MagicData.getPlayerMagicData(player);
        var spell = SpellRegistry.PRECISION_SHOT.get();
        helper.assertTrue(start(player, level) && data.getCastDurationRemaining() == 0,
                "Precision Shot must start with zero cast duration");
        tickMagic(player);
        helper.assertTrue(!data.isCasting() && data.getMana() == MANA - manaCost
                        && spell.getSpellCooldown() == 100 && data.getPlayerCooldowns().isOnCooldown(spell),
                "Precision Shot must pay " + manaCost + " mana and start its five-second cooldown");
    }

    private static boolean start(ServerPlayer player, int level) {
        return SpellRegistry.PRECISION_SHOT.get().attemptInitiateCast(
                ItemStack.EMPTY, level, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
    }

    private static void setRounds(ItemStack gun, int rounds) {
        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(rounds));
    }

    private static void tickMagic(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
    }

    private static List<Bullet> bullets(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(8),
                bullet -> bullet.getOwner() == player);
    }

    private static void withPlayer(GameTestHelper helper, Consumer<ServerPlayer> verify) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "precision-shot-test"));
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

    private static ResourceLocation assortie(String path) {
        return ResourceLocation.fromNamespaceAndPath("artificesassortie", path);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Integer> reserveComponent() {
        return (DataComponentType<Integer>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(assortie("enchanted_magazine_ammo"));
    }
}
