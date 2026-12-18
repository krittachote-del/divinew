package com.example.divine.client;

import com.example.divine.DivineMod;
import com.example.divine.network.HeavenState;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Gold fog and a gold sky while the heaven signal is active. The banner is the server's title. */
@Mod.EventBusSubscriber(modid = DivineMod.MODID, value = Dist.CLIENT)
public class HeavenEvents {

    private static boolean heaven(Minecraft mc) {
        return mc.level != null && mc.level.getGameTime() < HeavenState.endGameTime;
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (heaven(Minecraft.getInstance())) {
            event.setRed(1.0F);
            event.setGreen(0.84F);
            event.setBlue(0.35F);
        }
    }

    @SubscribeEvent
    public static void onLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        if (heaven(Minecraft.getInstance())) {
            HeavenRenderer.drawSky(event.getPoseStack());
        }
    }
}
