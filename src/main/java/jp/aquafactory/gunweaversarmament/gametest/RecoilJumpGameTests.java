package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.RecoilState;
import io.redspace.irons_artifice.data.ShotComponents;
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
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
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
public final class RecoilJumpGameTests {
    private static final String ASSORTIE = "artificesassortie";
    private static final int MANA = 40;

    private RecoilJumpGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void recoilJumpFiresDownwardDuringFireDelay(GameTestHelper helper) {
        assertJump(helper, 1, 1.0, false);
        assertJump(helper, 6, 1.5, false);
        assertJump(helper, 6, 1.5, true);
        helper.succeed();
    }

    private static void assertJump(GameTestHelper helper, int spellLevel, double expectedMultiplier, boolean withBoots) {
        withPlayer(helper, player -> {
            var gunItem = IronsArtificeItems.BLUNDERBUSS.get();
            var gun = new ItemStack(gunItem);
            setRounds(gun, 2);
            player.getInventory().setItem(0, gun);
            if (withBoots) {
                player.setShiftKeyDown(true);
                player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS.get()));
            }
            var profile = GunplayManager.compose(player, gunItem.getGun(), gun);
            double strength = profile.value(ShotComponents.CHARACTER_BLOWBACK);
            FireDelayState.start(player, gun, 80, 1);
            RecoilState.addImpulse(player, helper.getLevel().getGameTime(), profile);
            List<Vec3> directions = new ArrayList<>();
            Consumer<GunShootEvent.Pre> observeShot = event -> {
                if (event.getEntity() == player) {
                    directions.add(event.getDirection());
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GunShootEvent.Pre.class, observeShot);
            try {
                helper.assertTrue(start(player, spellLevel), "Active fire delay must allow Recoil Jump to start");
                tickMagic(player);
            } finally {
                NeoForge.EVENT_BUS.unregister(observeShot);
            }

            var spell = SpellRegistry.RECOIL_JUMP.get();
            var data = MagicData.getPlayerMagicData(player);
            helper.assertTrue(!data.isCasting() && GunItem.getMagazine(gun).count() == 1
                            && data.getMana() == MANA - spell.getManaCost(spellLevel)
                            && data.getPlayerCooldowns().isOnCooldown(spell)
                            && bullets(player).size() == (int) profile.value(ShotComponents.PROJECTILE_COUNT),
                    "Recoil Jump must complete one ordinary-ammo shot with the gun's pellet count");
            helper.assertTrue(directions.equals(List.of(new Vec3(0, -1, 0))) && player.getXRot() == 0,
                    "The shot must aim straight down without changing the server-side view angle");
            var velocity = player.getDeltaMovement();
            double expectedY = (strength * expectedMultiplier * 0.5 + 0.05) * (withBoots ? 0.25 : 1.0);
            helper.assertTrue(Math.abs(velocity.y - expectedY) < 1e-6 && velocity.x == 0 && velocity.z == 0,
                    "Unexpected Recoil Jump velocity at level " + spellLevel + ": " + velocity + ", expected Y=" + expectedY);
            helper.assertTrue(FireDelayState.get(player).duration() == profile.fireDelayTicks()
                            && GunplayManager.tryFire(player, player.getLookAngle()) == FireOutcome.FIRE_DELAY_ACTIVE,
                    "The new firing cycle must gate the next ordinary shot");
        });
    }

    @GameTest(template = "gametest/basic_floor")
    public static void recoilJumpRejectsUnavailableGunBeforeConsumption(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var noBlowback = new ItemStack(IronsArtificeItems.MUSKET.get());
            setRounds(noBlowback, 1);
            player.getInventory().setItem(0, noBlowback);
            helper.assertTrue(!start(player, 1), "A gun without blowback must reject the cast");
            assertNoBlowbackMessage(helper, player, noBlowback);
            assertNoCastCost(helper, player, noBlowback, 1);

            var gun = new ItemStack(IronsArtificeItems.BLUNDERBUSS.get());
            var bufferSpring = new ItemStack(IronsArtificeItems.BUFFER_SPRING.get());
            var modifiers = new GunContainer(gun);
            modifiers.setItem(0, bufferSpring);
            setRounds(gun, 1);
            player.getInventory().setItem(0, gun);
            helper.assertTrue(!start(player, 1), "Buffer Spring must make the cast fail");
            assertNoBlowbackMessage(helper, player, gun);
            assertNoCastCost(helper, player, gun, 1);

            modifiers.setItem(0, ItemStack.EMPTY);
            setRounds(gun, 0);
            helper.assertTrue(!start(player, 1), "An empty gun must reject the cast");
            assertNoCastCost(helper, player, gun, 0);

            setRounds(gun, 1);
            ReloadState.start(gun, 40, 1, 1, null);
            helper.assertTrue(!start(player, 1), "A reloading gun must reject the cast");
            assertNoCastCost(helper, player, gun, 1);
            ReloadState.remove(gun);

            helper.assertTrue(start(player, 1), "A loaded gun with blowback must allow the cast to start");
            modifiers.setItem(0, bufferSpring);
            tickMagic(player);
            assertNoBlowbackMessage(helper, player, gun);
            assertNoCastCost(helper, player, gun, 1);
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void recoilJumpConsumesAssortieReserve(GameTestHelper helper) {
        if (ModList.get().isLoaded(ASSORTIE)) {
            withPlayer(helper, player -> {
                var gun = new ItemStack(BuiltInRegistries.ITEM.get(assortie("echowork_long_gun")));
                var modifier = new ItemStack(BuiltInRegistries.ITEM.get(assortie("enchanted_magazine_modifier")));
                var reserve = reserveComponent();
                modifier.set(reserve, 2);
                new GunContainer(gun).setItem(0, modifier);
                setRounds(gun, 0);
                player.getInventory().setItem(0, gun);

                helper.assertTrue(start(player, 1), "An Assortie reserve round must allow the cast to start");
                tickMagic(player);
                helper.assertTrue(GunItem.getMagazine(gun).isEmpty() && bullets(player).size() == 1
                                && new GunContainer(gun).getItem(0).getOrDefault(reserve, 0) == 1,
                        "Recoil Jump must fire using exactly one Assortie reserve round");
            });
        }
        helper.succeed();
    }

    private static void assertNoBlowbackMessage(GameTestHelper helper, TestPlayer player, ItemStack gun) {
        helper.assertTrue(player.actionBar != null
                        && player.actionBar.getContents() instanceof TranslatableContents translation
                        && translation.getKey().equals("ui.gunweaversarmament.no_blowback")
                        && gun.getHoverName().equals(translation.getArgs()[0]),
                "The no-blowback message must show the held gun's display name");
        player.actionBar = null;
    }

    private static void assertNoCastCost(GameTestHelper helper, ServerPlayer player, ItemStack gun, int rounds) {
        var data = MagicData.getPlayerMagicData(player);
        helper.assertTrue(!data.isCasting() && data.getMana() == MANA && bullets(player).isEmpty()
                        && !data.getPlayerCooldowns().isOnCooldown(SpellRegistry.RECOIL_JUMP.get())
                        && GunItem.getMagazine(gun).count() == rounds,
                "Failed Recoil Jump must preserve mana, cooldown, ammo, and projectile count");
    }

    private static boolean start(ServerPlayer player, int level) {
        return SpellRegistry.RECOIL_JUMP.get().attemptInitiateCast(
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

    private static void withPlayer(GameTestHelper helper, Consumer<TestPlayer> verify) {
        var level = helper.getLevel();
        var player = new TestPlayer(level);
        var position = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0, 0);
        level.addNewPlayer(player);
        try {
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
        return ResourceLocation.fromNamespaceAndPath(ASSORTIE, path);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Integer> reserveComponent() {
        return (DataComponentType<Integer>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(assortie("enchanted_magazine_ammo"));
    }

    private static final class TestPlayer extends FakePlayer {
        private Component actionBar;

        private TestPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "recoil-jump-test"));
        }

        @Override
        public void displayClientMessage(@NotNull Component message, boolean overlay) {
            if (overlay) {
                actionBar = message;
            }
        }
    }
}
