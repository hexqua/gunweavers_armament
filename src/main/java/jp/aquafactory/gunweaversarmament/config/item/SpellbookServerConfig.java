package jp.aquafactory.gunweaversarmament.config.item;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class SpellbookServerConfig {
    public final ModConfigSpec.IntValue intervalSeconds;
    public final ModConfigSpec.IntValue manaCost;
    public final ModConfigSpec.IntValue capacity;
    public final ModConfigSpec.IntValue fieldManualCooldownSeconds;
    public final ModConfigSpec.IntValue fieldManualFlatReductionSeconds;
    public final ModConfigSpec.IntValue fieldManualRemainingReductionPercent;

    public SpellbookServerConfig(ModConfigSpec.Builder builder) {
        builder.push("marshalsSpellManual");
        intervalSeconds = builder.comment("Seconds of equipped time between ammunition generation attempts.")
                .defineInRange("intervalSeconds", 5, 1, Integer.MAX_VALUE / 20);
        manaCost = builder.comment("Mana spent to generate one round.")
                .defineInRange("manaCost", 15, 0, Integer.MAX_VALUE);
        capacity = builder.comment("Maximum rounds stored by one manual.")
                .defineInRange("capacity", 6, 0, Integer.MAX_VALUE);
        builder.pop();

        builder.push("gunweaversFieldManual");
        fieldManualCooldownSeconds = builder.comment("Seconds between successful cooldown reductions.")
                .defineInRange("triggerCooldownSeconds", 1, 0, Integer.MAX_VALUE);
        fieldManualFlatReductionSeconds = builder.comment("Fixed cooldown reduction in seconds per spell.")
                .defineInRange("flatReductionSeconds", 0, 0, Integer.MAX_VALUE);
        fieldManualRemainingReductionPercent = builder.comment("Percentage of each spell's remaining cooldown to reduce.")
                .defineInRange("remainingReductionPercent", 10, 0, 100);
        builder.pop();
    }
}
