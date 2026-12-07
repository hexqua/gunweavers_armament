package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.damage.DamageSources;
import io.redspace.irons_artifice.registry.IronsArtificeEntities;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerCooldowns;
import io.redspace.ironsspellbooks.compat.Curios;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualConfig;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.NotNull;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.UUID;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class FieldManualGameTests {
    private static final int TOTAL_COOLDOWN = 200;

    private FieldManualGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void advancesOnlyEquippedManualSpellsOnce(GameTestHelper helper) {
        var player = new TestPlayer(helper.getLevel());
        var fireball = SpellRegistry.FIREBALL_SPELL.get();
        var heal = SpellRegistry.HEAL_SPELL.get();
        var magicMissile = SpellRegistry.MAGIC_MISSILE_SPELL.get();
        var book = manual(fireball, heal);
        var curios = CuriosApi.getCuriosInventory(player).orElseThrow();
        var cooldowns = MagicData.getPlayerMagicData(player).getPlayerCooldowns();
        cooldowns.addCooldown(fireball, TOTAL_COOLDOWN, 100);
        cooldowns.addCooldown(heal, TOTAL_COOLDOWN);
        cooldowns.addCooldown(magicMissile, TOTAL_COOLDOWN, 100);
        var bullet = createBullet(helper);
        try {
            var damage = DamageSources.bullet(helper.getLevel(), bullet, player);
            player.setItemInHand(InteractionHand.MAIN_HAND, book);
            killMob(helper, damage);
            assertCooldown(helper, player, fireball, 100);

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            curios.addTransientSlotModifier(Curios.SPELLBOOK_SLOT,
                    ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "field_manual_test"),
                    1, AttributeModifier.Operation.ADD_VALUE);
            curios.setEquippedCurio(Curios.SPELLBOOK_SLOT, 0, book);
            curios.setEquippedCurio(Curios.SPELLBOOK_SLOT, 1, manual(fireball));
            helper.assertTrue(curios.findCurios(Curios.SPELLBOOK_SLOT).size() == 2,
                    "Expected two equipped Field Manuals");

            killMob(helper, helper.getLevel().damageSources().playerAttack(player));
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(helper.makeMockPlayer(GameType.SURVIVAL), damage));
            assertCooldown(helper, player, fireball, 100);
            helper.assertTrue(player.notifications == 0, "Rejected kills must not play the Field Manual sound");

            killMob(helper, damage);
            assertCooldown(helper, player, fireball, 90);
            assertCooldown(helper, player, heal, 180);
            assertCooldown(helper, player, magicMissile, 100);
            helper.assertTrue(player.notifications == 1, "One successful kill must play the Field Manual sound once");
            helper.succeed();
        } finally {
            bullet.discard();
            player.discard();
        }
    }

    @GameTest(template = "gametest/basic_floor")
    @SuppressWarnings("resource")
    public static void startsIntervalOnlyWhenCooldownChanges(GameTestHelper helper) {
        // プレイヤーと弾丸はワールドに追加せず、最後のステップで破棄する。
        var probe = new KillProbe(helper);
        helper.startSequence()
                .thenExecute(() -> {
                    probe.killWithRemaining(9);
                    probe.assertResult(9, 0);
                    probe.killWithRemaining(10);
                    probe.assertResult(9, 1);
                })
                .thenExecuteAfter(19, () -> {
                    probe.killWithRemaining(100);
                    probe.assertResult(100, 1);
                })
                .thenExecuteAfter(1, () -> {
                    try (probe) {
                        probe.killWithRemaining(100);
                        probe.assertResult(90, 2);
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void fixedReductionAndZeroInterval(GameTestHelper helper) {
        var interval = MarshalManualConfig.FIELD_MANUAL_COOLDOWN_SECONDS;
        var fixed = MarshalManualConfig.FIELD_MANUAL_FLAT_REDUCTION_SECONDS;
        int oldInterval = interval.get();
        int oldFixed = fixed.get();
        try (var probe = new KillProbe(helper)) {
            interval.set(0);
            fixed.set(1);
            probe.killWithRemaining(100);
            probe.assertResult(70, 1);
            probe.killWithRemaining(100);
            probe.assertResult(70, 2);
            probe.killWithRemaining(19);
            helper.assertTrue(!probe.cooldowns.isOnCooldown(probe.spell),
                    "A reduction exceeding the remaining duration must remove the cooldown");
            helper.assertTrue(probe.player.notifications == 3, "Removing the cooldown must count as a reduction");
            helper.succeed();
        } finally {
            fixed.set(oldFixed);
            interval.set(oldInterval);
        }
    }

    @GameTest(template = "gametest/basic_floor")
    public static void optionalOilBulletDamageAdvancesCooldown(GameTestHelper helper) {
        if (ModList.get().isLoaded("artificesassortie")) {
            try (var probe = new KillProbe(helper)) {
                var damageType = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE,
                                ResourceLocation.fromNamespaceAndPath("artificesassortie", "oil_bullet")));
                probe.cooldowns.addCooldown(probe.spell, TOTAL_COOLDOWN, 100);
                killMob(helper, new DamageSource(damageType, probe.bullet, probe.player));
                probe.assertResult(90, 1);
            }
        }
        helper.succeed();
    }

    private static ItemStack manual(AbstractSpell... spells) {
        var stack = ItemRegistry.GUNWEAVERS_FIELD_MANUAL.toStack();
        var container = ISpellContainer.get(stack).mutableCopy();
        for (var spell : spells) {
            container.addSpell(spell, 1, false);
        }
        ISpellContainer.set(stack, container.toImmutable());
        return stack;
    }

    private static Entity createBullet(GameTestHelper helper) {
        return IronsArtificeEntities.BULLET.get().create(helper.getLevel());
    }

    private static void killMob(GameTestHelper helper, DamageSource damage) {
        var target = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
        try {
            helper.assertTrue(target.hurt(damage, 100) && target.isDeadOrDying(),
                    "Damage did not kill the target");
        } finally {
            target.discard();
        }
    }

    private static void assertCooldown(GameTestHelper helper, TestPlayer player, AbstractSpell spell, int remaining) {
        var entry = MagicData.getPlayerMagicData(player).getPlayerCooldowns().getSpellCooldowns().get(spell.getSpellId());
        helper.assertTrue(entry != null && entry.getCooldownRemaining() == remaining
                        && entry.getSpellCooldown() == TOTAL_COOLDOWN,
                spell.getSpellId() + " expected cooldown " + remaining + "/" + TOTAL_COOLDOWN + ", got "
                        + (entry == null ? "missing" : entry.getCooldownRemaining() + "/" + entry.getSpellCooldown()));
    }

    private static final class TestPlayer extends FakePlayer {
        private int notifications;

        private TestPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "field-manual-test"));
        }

        @Override
        public void playNotifySound(@NotNull SoundEvent sound, @NotNull SoundSource source, float volume, float pitch) {
            if (sound == SoundRegistry.GUNWEAVERS_ACCEL.get()) {
                notifications++;
            }
        }
    }

    private static final class KillProbe implements AutoCloseable {
        private final GameTestHelper helper;
        private final TestPlayer player;
        private final Entity bullet;
        private final AbstractSpell spell = SpellRegistry.FIREBALL_SPELL.get();
        private final PlayerCooldowns cooldowns;

        private KillProbe(GameTestHelper helper) {
            this.helper = helper;
            player = new TestPlayer(helper.getLevel());
            bullet = createBullet(helper);
            cooldowns = MagicData.getPlayerMagicData(player).getPlayerCooldowns();
            CuriosApi.getCuriosInventory(player).orElseThrow().setEquippedCurio(Curios.SPELLBOOK_SLOT, 0, manual(spell));
        }

        private void killWithRemaining(int remaining) {
            cooldowns.addCooldown(spell, TOTAL_COOLDOWN, remaining);
            killMob(helper, DamageSources.bullet(helper.getLevel(), bullet, player));
        }

        private void assertResult(int remaining, int notifications) {
            assertCooldown(helper, player, spell, remaining);
            helper.assertTrue(player.notifications == notifications,
                    "Expected " + notifications + " Field Manual sounds, got " + player.notifications);
        }

        @Override
        public void close() {
            bullet.discard();
            player.discard();
        }
    }
}
