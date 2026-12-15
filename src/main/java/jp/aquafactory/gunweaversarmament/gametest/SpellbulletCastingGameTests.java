package jp.aquafactory.gunweaversarmament.gametest;

import com.ironsspellbullet.component.ModDataComponents;
import com.ironsspellbullet.component.SpellChamberData;
import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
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
public final class SpellbulletCastingGameTests {
    private SpellbulletCastingGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void specialAmmoPreventsCastStart(GameTestHelper helper) {
        withSpellbulletPlayer(helper, Loaded::verifyCastStart);
    }

    @GameTest(template = "gametest/basic_floor")
    public static void specialAmmoPreventsLongCastActivation(GameTestHelper helper) {
        withSpellbulletPlayer(helper, Loaded::verifyLongCastActivation);
    }

    @GameTest(template = "gametest/basic_floor")
    public static void specialAmmoInterruptsContinuousCastBetweenActivations(GameTestHelper helper) {
        withSpellbulletPlayer(helper, Loaded::verifyContinuousCast);
    }

    private static void withSpellbulletPlayer(GameTestHelper helper, Consumer<CastProbe> verify) {
        if (ModList.get().isLoaded("irons_spell_bullet")) {
            try (var probe = new CastProbe(helper)) {
                verify.accept(probe);
            }
        }
        helper.succeed();
    }

    private static final class Loaded {
        private static void verifyCastStart(CastProbe probe) {
            var spell = SpellRegistry.QUICK_BULLET.get();
            var normal = SpellChamberData.SpellSlotEntry.EMPTY;
            var special = specialRound();
            for (var rounds : List.of(List.of(special), List.of(normal, special))) {
                var chamber = load(probe.gun, rounds);
                probe.helper.assertTrue(!probe.start(spell), "A special round anywhere in the gun must reject casting");
                assertRejected(probe, spell, chamber, CastProbe.MANA, 0);
                probe.helper.assertTrue(!probe.data.getPlayerCooldowns().isOnCooldown(spell),
                        "A rejected cast start must leave the spell ready");
                probe.messages.clear();
            }

            load(probe.gun, List.of(normal));
            probe.helper.assertTrue(probe.start(spell), "A normal round must allow casting");
            probe.tick();
            probe.helper.assertTrue(!probe.data.isCasting() && probe.messages.isEmpty(),
                    "A normal round must allow Quick Bullet to finish without a notification");
            probe.helper.assertValueEqual(probe.bullets().size(), 1, "Quick Bullet projectile count");
            probe.helper.assertValueEqual(GunItem.getMagazine(probe.gun).count(), 1, "Quick Bullet preserves ammo");
            probe.helper.assertValueEqual(probe.data.getMana(), (float) (CastProbe.MANA - spell.getManaCost(1)),
                    "Mana after Quick Bullet");
        }

        private static void verifyLongCastActivation(CastProbe probe) {
            var spell = SpellRegistry.MANA_BULLET.get();
            var normal = SpellChamberData.SpellSlotEntry.EMPTY;
            load(probe.gun, List.of(normal));
            probe.helper.assertTrue(probe.start(spell), "A normal round must allow the long cast to start");
            var chamber = load(probe.gun, List.of(normal, specialRound()));
            for (int ticks = probe.data.getCastDurationRemaining(); ticks > 0; ticks--) {
                probe.data.handleCastDuration();
            }

            probe.tick();
            assertRejected(probe, spell, chamber, CastProbe.MANA, 0);
            probe.helper.assertTrue(!probe.data.getPlayerCooldowns().isOnCooldown(spell),
                    "A blocked long cast must not start the spell cooldown");
        }

        private static void verifyContinuousCast(CastProbe probe) {
            var spell = SpellRegistry.LIKE_TURRET.get();
            var normal = SpellChamberData.SpellSlotEntry.EMPTY;
            load(probe.gun, List.of(normal, normal));
            probe.helper.assertTrue(probe.start(spell), "Normal rounds must allow continuous casting");
            int ticksUntilActivation = probe.data.getCastDurationRemaining() % MagicManager.CONTINUOUS_CAST_TICK_INTERVAL;
            for (int tick = 0; tick < ticksUntilActivation; tick++) {
                probe.tick();
            }
            probe.tick();
            float mana = probe.data.getMana();
            probe.helper.assertTrue(probe.data.isCasting() && probe.bullets().size() == 1 && mana < CastProbe.MANA
                            && probe.data.getCastDurationRemaining() % MagicManager.CONTINUOUS_CAST_TICK_INTERVAL != 0,
                    "The first activation must shoot and leave the cast between activation ticks");

            var chamber = load(probe.gun, List.of(specialRound()));
            probe.tick();
            assertRejected(probe, spell, chamber, mana, 1);
            probe.helper.assertTrue(probe.data.getPlayerCooldowns().isOnCooldown(spell),
                    "An interrupted continuous cast must keep its usual cooldown");
        }

        private static SpellChamberData.SpellSlotEntry specialRound() {
            var fireball = io.redspace.ironsspellbooks.api.registry.SpellRegistry.FIREBALL_SPELL.get();
            return new SpellChamberData.SpellSlotEntry(fireball.getSpellResource().toString(), 1);
        }

        private static SpellChamberData load(ItemStack gun, List<SpellChamberData.SpellSlotEntry> rounds) {
            var chamber = new SpellChamberData(rounds);
            GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(rounds.size()));
            gun.set(ModDataComponents.LOADED_SPELLS.get(), chamber);
            return chamber;
        }

        private static void assertRejected(CastProbe probe, AbstractSpell spell, SpellChamberData chamber,
                                           float mana, int bullets) {
            probe.helper.assertTrue(!probe.data.isCasting() && probe.data.getMana() == mana
                            && probe.bullets().size() == bullets
                            && GunItem.getMagazine(probe.gun).count() == chamber.count()
                            && chamber.equals(probe.gun.get(ModDataComponents.LOADED_SPELLS.get())),
                    "The rejected activation must preserve mana and both magazines without shooting");
            var expected = Component.translatable("ui.gunweaversarmament.failed_by_spellbullet",
                    spell.getDisplayName(probe.player)).withStyle(ChatFormatting.RED);
            probe.helper.assertValueEqual(probe.messages, List.of(new Notice(expected, true)),
                    "Exactly one red action bar message with the translated spell name");
        }
    }

    private record Notice(Component text, boolean actionBar) {
    }

    private static final class CastProbe implements AutoCloseable {
        private static final int MANA = 100;
        private final GameTestHelper helper;
        private final FakePlayer player;
        private final MagicData data;
        private final ItemStack gun = IronsArtificeItems.SIX_SHOOTER.toStack();
        private final List<Notice> messages = new ArrayList<>();

        private CastProbe(GameTestHelper helper) {
            this.helper = helper;
            ServerLevel level = helper.getLevel();
            player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "spellbullet-cast-test")) {
                @Override
                public void displayClientMessage(@NotNull Component message, boolean overlay) {
                    messages.add(new Notice(message, overlay));
                }
            };
            var pos = helper.absolutePos(new BlockPos(1, 2, 1));
            player.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, -90, -75);
            level.addNewPlayer(player);
            SpellConfigManager.onDatapackSync(new OnDatapackSyncEvent(level.getServer().getPlayerList(), player));
            data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            data.setMana(MANA);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            player.getInventory().setItem(0, gun);
        }

        private boolean start(AbstractSpell spell) {
            return spell.attemptInitiateCast(ItemStack.EMPTY, 1, player.level(), player,
                    CastSource.SPELLBOOK, true, "spellbook");
        }

        private void tick() {
            NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
        }

        private List<Bullet> bullets() {
            return player.level().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(8),
                    bullet -> bullet.getOwner() == player);
        }

        @Override
        public void close() {
            data.resetCastingState();
            bullets().forEach(Bullet::discard);
            player.discard();
        }
    }
}
