package jp.aquafactory.gunweaversarmament.config.spell;

import jp.aquafactory.gunweaversarmament.config.ServerConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class JointMagazineServerConfig {
    private final ModConfigSpec.IntValue manaCostPerShot;
    public final ModConfigSpec.DoubleValue fireCountMultiplierSetting;

    public JointMagazineServerConfig(ModConfigSpec.Builder builder) {
        builder.push("jointMagazine");
        manaCostPerShot = builder.comment("Additional mana spent for each Joint Magazine shot.")
                .defineInRange("manaCostPerShot", 10, 0, Integer.MAX_VALUE);
        fireCountMultiplierSetting = builder.comment("Maximum shots per Joint Magazine cast as a multiplier of the gun's base magazine capacity.",
                        "The multiplier is rounded to two decimal places before calculating the shot limit.")
                .defineInRange("fireCountMultiplier", 2.0, 0.0, Integer.MAX_VALUE / 100.0);
        builder.pop();
    }

    public int manaCostPerShot() {
        return ServerConfig.value(manaCostPerShot);
    }

    public BigDecimal fireCountMultiplier() {
        return BigDecimal.valueOf(ServerConfig.value(fireCountMultiplierSetting)).setScale(2, RoundingMode.HALF_UP);
    }
}
