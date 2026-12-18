package com.example.divine.client;

import com.example.divine.DivineMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** A large gold sphere drawn around the camera after the sky, so the whole sky looks golden. */
public final class HeavenRenderer {

    private static final ResourceLocation WHITE =
            new ResourceLocation(DivineMod.MODID, "textures/entity/divine_white.png");
    private static final double RADIUS = 100.0D;
    private static final int LAT = 16;
    private static final int LON = 24;

    private HeavenRenderer() {
    }

    public static void drawSky(PoseStack pose) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        RenderType type = RenderType.entityTranslucentEmissive(WHITE);
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f m = pose.last().pose();

        for (int i = 0; i < LAT; i++) {
            double p0 = Math.PI * i / LAT;
            double p1 = Math.PI * (i + 1) / LAT;
            for (int j = 0; j < LON; j++) {
                double t0 = 2 * Math.PI * j / LON;
                double t1 = 2 * Math.PI * (j + 1) / LON;
                quad(vc, m,
                        point(p0, t0), point(p0, t1), point(p1, t1), point(p1, t0),
                        1.0f, 0.86f, 0.42f, 0.9f);
            }
        }
        buffers.endBatch(type);
    }

    private static Vec3 point(double phi, double theta) {
        return new Vec3(RADIUS * Math.sin(phi) * Math.cos(theta),
                RADIUS * Math.cos(phi),
                RADIUS * Math.sin(phi) * Math.sin(theta));
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                             float r, float g, float bl, float al) {
        float f = al * 0.6f;
        vert(vc, m, a, r, g, bl, f);
        vert(vc, m, b, r, g, bl, f);
        vert(vc, m, c, r, g, bl, f);
        vert(vc, m, d, r, g, bl, f);
        vert(vc, m, a, r, g, bl, f);
        vert(vc, m, d, r, g, bl, f);
        vert(vc, m, c, r, g, bl, f);
        vert(vc, m, b, r, g, bl, f);
    }

    private static void vert(VertexConsumer vc, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
        Vector4f v = m.transform(new Vector4f((float) p.x, (float) p.y, (float) p.z, 1.0f));
        vc.vertex(v.x(), v.y(), v.z())
                .color(r, g, b, a)
                .uv(0.5f, 0.5f)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0f, 1.0f, 0.0f)
                .endVertex();
    }
}
