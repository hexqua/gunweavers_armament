package jp.aquafactory.gunweaversarmament.spell.jointmagazine;

import io.redspace.irons_artifice.data.FireMode;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.PendingShot;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.config.ServerConfig;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.spell.AbstractGunweavingSpell;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotEffect;
import jp.aquafactory.gunweaversarmament.spell.tripleburst.TripleBurstSpell;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

public final class JointMagazineSpell extends AbstractGunweavingSpell {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "joint_magazine");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.EPIC)
            .setMaxLevel(1)
            .setCooldownSeconds(12)
            .build();

    public JointMagazineSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 0;
        baseManaCost = 10;
        manaCostPerLevel = 0;
        castTime = 60;
    }

    @Override
    public ResourceLocation getSpellResource() {
        return ID;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return config;
    }

    @Override
    public CastType getCastType() {
        return CastType.CONTINUOUS;
    }

    @Override
    public boolean controlsContinuousFire() {
        return true;
    }

    @Override
    public int getEffectiveCastTime(int spellLevel, @Nullable LivingEntity caster) {
        int interval = MagicManager.CONTINUOUS_CAST_TICK_INTERVAL;
        int adjusted = super.getEffectiveCastTime(spellLevel, caster);
        return Math.max(1, Math.round(adjusted / (float) interval)) * interval;
    }

    @Override
    public Optional<SoundEvent> getCastStartSound() {
        return Optional.of(SoundRegistry.WEAVING_QUICK.get());
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.empty();
    }

    @Override
    public AnimationHolder getCastStartAnimation() {
        return AnimationHolder.none();
    }

    @Override
    public AnimationHolder getCastFinishAnimation() {
        return AnimationHolder.none();
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.require_ammo"),
                Component.translatable("ui.gunweaversarmament.tooltip.mana_cost_per_ammo",
                        ServerConfig.JOINT_MAGAZINE.manaCostPerShot()),
                fireCountInfo(caster));
    }

    private static MutableComponent fireCountInfo(@Nullable LivingEntity caster) {
        if (caster instanceof Player player && player.getMainHandItem().getItem() instanceof GunItem gun) {
            return Component.translatable("ui.gunweaversarmament.tooltip.fire_count_limit", fireCountLimit(gun));
        }
        String multiplier = ServerConfig.JOINT_MAGAZINE.fireCountMultiplier()
                .stripTrailingZeros().toPlainString();
        return Component.translatable("ui.gunweaversarmament.tooltip.fire_count_limit.no_gun", multiplier);
    }

    private static long fireCountLimit(GunItem gun) {
        return ServerConfig.JOINT_MAGAZINE.fireCountMultiplier()
                .multiply(BigDecimal.valueOf(gun.magazineCapacity()))
                .setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    @Override
    protected @Nullable Component checkCastStart(ServerPlayer player) {
        return TripleBurstSpell.isBurstActive(player)
                ? Component.translatable("ui.gunweaversarmament.denied_by_spell") : null;
    }

    @Override
    protected @Nullable Component checkShotConditions(ServerPlayer player, ItemStack stack, GunItem gun) {
        if (GunplayManager.compose(player, gun.getGun(), stack).fireMode() != FireMode.AUTO) {
            return Component.translatable("ui.gunweaversarmament.no_fullauto", stack.getHoverName());
        }
        return player.hasInfiniteMaterials() || MarshalManualReload.hasReserveRound(player) ? null
                : Component.translatable("ui.gunweaversarmament.insufficient_ammo_inventory", getDisplayName(player));
    }

    @Override
    protected boolean recheckShotConditionsDuringCast() {
        return false;
    }

    @Override
    protected HeldGun createHeldGun(ServerPlayer player) {
        PendingShot.clear(player);
        return new JointMagazineCast(player);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (magicData.getAdditionalCastData() instanceof JointMagazineCast cast) {
            cast.started = true;
        }
    }

    @Override
    public void onServerCastTick(Level level, int spellLevel, LivingEntity caster, @Nullable MagicData magicData) {
        if (!(caster instanceof ServerPlayer player) || magicData == null) {
            return;
        }
        if (!(magicData.getAdditionalCastData() instanceof JointMagazineCast cast) || !cast.matches(player)) {
            Utils.serverSideCancelCast(player);
            return;
        }
        if (!cast.started) {
            return;
        }
        if (cast.fireCountLimit > 0) {
            var outcome = GunweavingShot.fire(player, shotOptions().free().continuous(1), new MagazineShot(magicData));
            if (!isActive(magicData, cast) || outcome == FireOutcome.FIRE_DELAY_ACTIVE) {
                return;
            }
            if (!outcome.fired()) {
                Utils.serverSideCancelCast(player);
                return;
            }
            if (++cast.shotsFired < cast.fireCountLimit) {
                return;
            }
        }
        player.displayClientMessage(Component.translatable("ui.gunweaversarmament.canceled_by magazine_size",
                player.getMainHandItem().getHoverName()).withStyle(ChatFormatting.YELLOW), true);
        Utils.serverSideCancelCast(player);
    }

    private static boolean isActive(MagicData magicData, JointMagazineCast cast) {
        return magicData.isCasting() && magicData.getCastingSpell().getSpell() instanceof JointMagazineSpell
                && magicData.getAdditionalCastData() == cast;
    }

    private static boolean payForShot(ServerPlayer player, MagicData magicData) {
        if (!(magicData.getAdditionalCastData() instanceof JointMagazineCast cast) || !cast.started
                || !cast.matches(player) || !isActive(magicData, cast)) {
            return false;
        }
        int cost = player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
                ? ServerConfig.JOINT_MAGAZINE.manaCostPerShot() : 0;
        float mana = magicData.getMana();
        if (mana < cost) {
            return false;
        }
        if (!player.hasInfiniteMaterials() && !MarshalManualReload.consumeReserveRound(player)) {
            player.displayClientMessage(Component.translatable("ui.gunweaversarmament.canceled_by insufficient_ammo")
                    .withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        if (cost > 0) {
            magicData.setMana(mana - cost);
            if (magicData.getMana() != mana) {
                PacketDistributor.sendToPlayer(player, new SyncManaPacket(magicData));
            }
        }
        return true;
    }

    private static final class JointMagazineCast extends HeldGun {
        private final Level level;
        private final long fireCountLimit;
        private long shotsFired;
        private boolean started;

        private JointMagazineCast(ServerPlayer player) {
            super(player);
            level = player.level();
            fireCountLimit = player.getMainHandItem().getItem() instanceof GunItem gun ? fireCountLimit(gun) : 0;
        }

        @Override
        protected boolean matches(ServerPlayer player) {
            return player.level() == level && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                    && super.matches(player);
        }
    }

    private record MagazineShot(MagicData data) implements GunweavingShotEffect {
        @Override
        public boolean pay(ServerPlayer shooter, ShotProfile profile) {
            return profile.fireMode() == FireMode.AUTO && payForShot(shooter, data);
        }
    }
}
