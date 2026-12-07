package jp.aquafactory.gunweaversarmament.item.spellbook;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class MarshalManualConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue INTERVAL_SECONDS;
    public static final ModConfigSpec.IntValue MANA_COST;
    public static final ModConfigSpec.IntValue CAPACITY;
    public static final ModConfigSpec.IntValue FIELD_MANUAL_COOLDOWN_SECONDS;
    public static final ModConfigSpec.IntValue FIELD_MANUAL_FLAT_REDUCTION_SECONDS;
    public static final ModConfigSpec.IntValue FIELD_MANUAL_REMAINING_REDUCTION_PERCENT;

    static {
        var builder = new ModConfigSpec.Builder();
        builder.push("marshalsSpellManual");
        INTERVAL_SECONDS = builder.comment("Seconds of equipped time between ammunition generation attempts.")
                .defineInRange("intervalSeconds", 5, 1, Integer.MAX_VALUE / 20);
        MANA_COST = builder.comment("Mana spent to generate one round.")
                .defineInRange("manaCost", 15, 0, Integer.MAX_VALUE);
        CAPACITY = builder.comment("Maximum rounds stored by one manual.")
                .defineInRange("capacity", 6, 0, Integer.MAX_VALUE);
        builder.pop();
        builder.push("gunweaversFieldManual");
        FIELD_MANUAL_COOLDOWN_SECONDS = builder.comment("Seconds between successful cooldown reductions.")
                .defineInRange("triggerCooldownSeconds", 1, 0, Integer.MAX_VALUE);
        FIELD_MANUAL_FLAT_REDUCTION_SECONDS = builder.comment("Fixed cooldown reduction in seconds per spell.")
                .defineInRange("flatReductionSeconds", 0, 0, Integer.MAX_VALUE);
        FIELD_MANUAL_REMAINING_REDUCTION_PERCENT = builder.comment("Percentage of each spell's remaining cooldown to reduce.")
                .defineInRange("remainingReductionPercent", 10, 0, 100);
        builder.pop();
        SPEC = builder.build();
    }

    private MarshalManualConfig() {
    }

    static int value(ModConfigSpec.IntValue setting) {
        return SPEC.isLoaded() ? setting.get() : setting.getDefault();
    }
}
