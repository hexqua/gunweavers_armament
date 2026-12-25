package jp.aquafactory.gunweaversarmament.spell.riggedsoul;

import io.redspace.irons_artifice.entity.SoulfireCoin;
import io.redspace.irons_artifice.registry.IronsArtificeEntities;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

public final class RiggedSoulSpell extends AbstractSpell {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "rigged_soul");
    private static final int MAX_COINS = 8;
    private static final float FAN_HALF_ANGLE = 30.0F;
    private static final float YAW_JITTER = 10.0F;
    private static final float ELEVATION_JITTER = 5.0F;
    private static final double LAUNCH_SPEED = 1.10;

    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.LEGENDARY)
            .setMaxLevel(3)
            .setCooldownSeconds(8)
            .build();

    public RiggedSoulSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 5;
        baseManaCost = 100;
        manaCostPerLevel = 40;
        castTime = 0;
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
        return CastType.INSTANT;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundRegistry.WEAVING_COIN.get());
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.coin_count", coinCount(spellLevel, caster)));
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (!(caster instanceof ServerPlayer player)) {
            return;
        }

        var serverLevel = player.serverLevel();
        var origin = player.getEyePosition();
        var random = serverLevel.getRandom();
        int count = coinCount(spellLevel, player);
        float headYaw = player.getYHeadRot();
        // Minecraft のピッチは下向きが正。視線の上下を斜め上の投げ上げ角に写す。
        float elevation = Mth.lerp((90.0F - Mth.clamp(player.getXRot(), -90.0F, 90.0F)) / 180.0F, 15.0F, 55.0F);
        for (int i = 0; i < count; i++) {
            float fanOffset = count == 1 ? 0.0F : Mth.lerp((float) i / (count - 1), -FAN_HALF_ANGLE, FAN_HALF_ANGLE);
            float yaw = headYaw + fanOffset + Mth.nextFloat(random, -YAW_JITTER, YAW_JITTER);
            float launchElevation = elevation + Mth.nextFloat(random, -ELEVATION_JITTER, ELEVATION_JITTER);
            var coin = new SoulfireCoin(IronsArtificeEntities.SOUL.get(), serverLevel);
            coin.setPos(origin);
            coin.setDeltaMovement(Vec3.directionFromRotation(-launchElevation, yaw).scale(LAUNCH_SPEED));
            serverLevel.addFreshEntity(coin);
        }
        super.onCast(level, spellLevel, caster, source, magicData);
    }

    private int coinCount(int spellLevel, LivingEntity caster) {
        double count = Math.floor(getSpellPower(spellLevel, caster) / 5.0) + 1.0;
        return (int) Mth.clamp(count, 1.0, MAX_COINS);
    }
}
