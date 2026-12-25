package jp.aquafactory.gunweaversarmament.spell.sparkchain;

import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public final class SparkChainSpell extends AbstractGunweavingSpell {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "spark_chain");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.UNCOMMON)
            .setMaxLevel(5)
            .setCooldownSeconds(8)
            .build();

    public SparkChainSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 5;
        baseManaCost = 30;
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
    public List<MutableComponent> getUniqueInfo(int spellLevel, @Nullable LivingEntity caster) {
        int cores = caster instanceof Player player ? SparkChainOnHit.countCores(player.getMainHandItem()) : 0;
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.require_ammo"),
                Component.translatable("ui.gunweaversarmament.tooltip.chain_damage",
                        SparkChainOnHit.damagePercent(cores)),
                Component.translatable("ui.irons_spellbooks.max_victims",
                        SparkChainOnHit.chainCount(baseChainCount(spellLevel, caster), cores)));
    }

    @Override
    protected @Nullable Component checkShotConditions(ServerPlayer player, ItemStack stack, GunItem gun) {
        return checkShotAmmo(player, GunplayManager.compose(player, gun.getGun(), stack));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (caster instanceof ServerPlayer player
                && fireGun(player, magicData, shotOptions(), new ChainShot(baseChainCount(spellLevel, player)))) {
            super.onCast(level, spellLevel, caster, source, magicData);
        }
    }

    private int baseChainCount(int spellLevel, @Nullable LivingEntity caster) {
        return Math.max(1, (int) Math.floor(1.0 + getSpellPower(spellLevel, caster) / 10.0));
    }

    private record ChainShot(int count) implements GunweavingShotEffect {
        @Override
        public void apply(GunShootEvent.Pre event) {
            SparkChainOnHit.prepare(event.getShotProfile(), count);
        }
    }
}
