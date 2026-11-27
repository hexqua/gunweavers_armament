package jp.aquafactory.gunweaversarmament;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;

@Mod(GunweaversArmament.MODID)
public class GunweaversArmament {
    public static final String MODID = "gunweaversarmament";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GunweaversArmament(IEventBus modEventBus, ModContainer modContainer) {
    }
}
