package jp.aquafactory.gunweaversarmament.spell.tripleburst;

import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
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
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotEffect;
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

public final class TripleBurstSpell extends AbstractGunweavingSpell {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "triple_burst");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.EPIC)
            .setMaxLevel(5)
            .setCooldownSeconds(5)
            .build();

    public static boolean isBurstActive(ServerPlayer player) {
        return TripleBurstSequence.isActive(player);
    }

    public TripleBurstSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 20;
        baseManaCost = 50;
        manaCostPerLevel = 15;
        castTime = 20;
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
        return CastType.LONG;
    }

    @Override
    protected OrdinaryFireDuringCast ordinaryFireDuringCast() {
        return OrdinaryFireDuringCast.INTERRUPT;
    }

    @Override
    public Optional<SoundEvent> getCastStartSound() {
        return Optional.of(SoundRegistry.GUNWEAVE_CAST.get());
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
        var power = getSpellPower(spellLevel, caster);
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.require_ammo"),
                Component.translatable("ui.gunweaversarmament.tooltip.damage",
                        Utils.stringTruncation(damagePercent(power), 1)),
                Component.translatable("ui.gunweaversarmament.tooltip.recoil_rate",
                        Utils.stringTruncation(recoilPercent(power), 1)));
    }

    @Override
    protected @Nullable Component checkShotConditions(ServerPlayer player, ItemStack stack, GunItem gun) {
        return checkShotAmmo(player, GunplayManager.compose(player, gun.getGun(), stack));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (caster instanceof ServerPlayer player && !TripleBurstSequence.isActive(player)) {
            var gun = player.getMainHandItem();
            int slot = player.getInventory().selected;
            var power = getSpellPower(spellLevel, caster);
            float damage = damagePercent(power) / 100.0F;
            float recoil = recoilPercent(power) / 100.0F;
            if (fireGun(player, magicData, shotOptions().withDamageAndRecoil(damage, recoil), GunweavingShotEffect.NONE)) {
                TripleBurstSequence.start(player, level, gun, slot, damage, recoil);
            }
        }
    }

    private static float damagePercent(float power) {
        return Math.max(0.0F, 40.0F + power * 0.25F);
    }

    private static float recoilPercent(float power) {
        return Math.max(0.0F, 100.0F - power * 0.5F);
    }
}
