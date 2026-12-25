package jp.aquafactory.gunweaversarmament.spell.liketurret;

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
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.spell.AbstractGunweavingSpell;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotEffect;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotOptions.FireDelay;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotOptions;
import jp.aquafactory.gunweaversarmament.spell.tripleburst.TripleBurstSpell;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class LikeTurretSpell extends AbstractGunweavingSpell {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "like_turret");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.UNCOMMON)
            .setMaxLevel(10)
            .setCooldownSeconds(5)
            .build();

    public LikeTurretSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 10;
        baseManaCost = 5;
        manaCostPerLevel = 1;
        castTime = 200;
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
        return getCastTime(spellLevel);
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
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        float power = getSpellPower(spellLevel, caster);
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.require_ammo"),
                Component.translatable("ui.gunweaversarmament.tooltip.fire_rate_bonus",
                        Utils.stringTruncation(fireRatePercent(power), 1)),
                Component.translatable("ui.gunweaversarmament.tooltip.recoil_rate",
                        Utils.stringTruncation(recoilPercent(power), 1)));
    }

    @Override
    protected FireDelay fireDelay() {
        return FireDelay.IGNORE;
    }

    @Override
    protected @Nullable Component checkCastStart(ServerPlayer player) {
        return TripleBurstSpell.isBurstActive(player)
                ? Component.translatable("ui.gunweaversarmament.denied_by_spell") : null;
    }

    @Override
    protected @Nullable Component checkShotConditions(ServerPlayer player, ItemStack stack, GunItem gun) {
        return checkShotAmmo(player, GunplayManager.compose(player, gun.getGun(), stack));
    }

    @Override
    protected boolean recheckShotConditionsDuringCast() {
        return false;
    }

    @Override
    protected HeldGun createHeldGun(ServerPlayer player) {
        PendingShot.clear(player);
        return new TurretCast(player);
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (magicData.getAdditionalCastData() instanceof TurretCast cast) {
            // Spellbooks の消費処理を通過した時点で、その区間の射撃を許可する。
            cast.effectiveSpellLevel = spellLevel;
        }
    }

    @Override
    public void onServerCastTick(Level level, int spellLevel, LivingEntity caster, @Nullable MagicData magicData) {
        if (!(caster instanceof ServerPlayer player) || magicData == null) {
            return;
        }
        if (!(magicData.getAdditionalCastData() instanceof TurretCast cast) || !cast.matches(player)) {
            Utils.serverSideCancelCast(player);
            return;
        }
        if (cast.effectiveSpellLevel == null) {
            return;
        }
        float power = getSpellPower(cast.effectiveSpellLevel, player);
        var outcome = GunweavingShot.fire(player,
                GunweavingShotOptions.standard(cast.fired ? FireDelay.RESPECT : FireDelay.IGNORE)
                        .continuous(fireRatePercent(power) / 100.0)
                        .withDamageAndRecoil(1, recoilPercent(power) / 100.0F), GunweavingShotEffect.NONE);
        if (outcome.fired()) {
            cast.fired = true;
        } else if (outcome != FireOutcome.FIRE_DELAY_ACTIVE) {
            Utils.serverSideCancelCast(player);
        }
    }

    private static float fireRatePercent(float power) {
        return Math.max(0.0001F, 100.0F + power * 0.5F);
    }

    private static float recoilPercent(float power) {
        return Math.max(0.0F, 100.0F - power * 0.2F);
    }

    private static final class TurretCast extends HeldGun {
        private final Level level;
        private @Nullable Integer effectiveSpellLevel;
        private boolean fired;

        private TurretCast(ServerPlayer player) {
            super(player);
            level = player.level();
        }

        @Override
        protected boolean matches(ServerPlayer player) {
            return player.level() == level && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                    && super.matches(player);
        }
    }
}
