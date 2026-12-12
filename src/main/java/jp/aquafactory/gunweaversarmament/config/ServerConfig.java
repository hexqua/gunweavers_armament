package jp.aquafactory.gunweaversarmament.config;

import jp.aquafactory.gunweaversarmament.config.item.SpellbookServerConfig;
import jp.aquafactory.gunweaversarmament.config.spell.JointMagazineServerConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ServerConfig {
    public static final SpellbookServerConfig SPELLBOOKS;
    public static final JointMagazineServerConfig JOINT_MAGAZINE;
    private static final ModConfigSpec SPEC;

    static {
        var builder = new ModConfigSpec.Builder();
        builder.push("items");
        SPELLBOOKS = new SpellbookServerConfig(builder);
        builder.pop();

        builder.push("spells");
        JOINT_MAGAZINE = new JointMagazineServerConfig(builder);
        builder.pop();
        SPEC = builder.build();
    }

    private ServerConfig() {
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC);
    }

    public static <T> T value(ModConfigSpec.ConfigValue<T> setting) {
        return SPEC.isLoaded() ? setting.get() : setting.getDefault();
    }
}
