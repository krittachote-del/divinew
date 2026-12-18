package com.example.divine.client;

import com.example.divine.DivineMod;
import com.example.divine.network.HeavenState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Gold fog, a gold sky, and the flickering banner while the heaven signal is active. */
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

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!heaven(mc)) {
            return;
        }
        drawBanner(event.getPoseStack(), mc);
    }

    private static void drawBanner(PoseStack ps, Minecraft mc) {
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        long t = mc.level.getGameTime();

        // an error box: dark gold, with a flicker every few frames
        boolean flicker = (t / 3) % 5 == 0;
        int boxAlpha = flicker ? 0x66 : 0xCC;
        GuiComponent.fill(ps, 0, h / 2 - 26, w, h / 2 + 26, (boxAlpha << 24) | 0x1A1400);

        Component main = Component.literal("DIVINE IS COMING TO WORLD");
        int mainWidth = mc.font.width(main);
        ps.pushPose();
        ps.translate(w / 2.0D, h / 2.0D - 10.0D, 0.0D);
        ps.scale(3.0F, 3.0F, 1.0F);
        mc.font.drawShadow(ps, main, -mainWidth / 2.0F, 0.0F, 0xFFFFD700);
        ps.popPose();

        Component small = Component.literal("ERROR 0x7FFFFFFF : THE WORLD AWAITS JUDGEMENT");
        int smallWidth = mc.font.width(small);
        mc.font.drawShadow(ps, small, w / 2.0F - smallWidth / 2.0F, h / 2.0F + 16.0F, 0xFFFFE680);
    }
}
