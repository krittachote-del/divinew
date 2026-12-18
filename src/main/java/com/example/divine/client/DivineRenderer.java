package com.example.divine.client;

import com.example.divine.DivineMod;
import com.example.divine.entity.DivineEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Divine is drawn by code: a robe, a head, two spinning halo rings, sweeping wings and glowing
 * eyes, all as smooth curved surfaces (not cubes). Everything is emissive, so it glows.
 */
public class DivineRenderer extends EntityRenderer<DivineEntity> {

    private static final ResourceLocation WHITE =
            new ResourceLocation(DivineMod.MODID, "textures/entity/divine_white.png");
    private static final int LAT = 10;
    private static final int LON = 14;
    private static final int TORUS_SEG = 36;
    private static final int TORUS_TUBE = 8;

    public DivineRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(DivineEntity entity) {
        return WHITE;
    }

    @Override
    public void render(DivineEntity entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - entity.getViewYRot(partialTick)));

        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        Painter p = new Painter(vc, pose.last().pose());
        float t = entity.tickCount + partialTick;
        boolean blink = (entity.tickCount % 80) < 4;

        // Robe: a tall ellipsoid, then a wider skirt below it
        ellipsoid(p, 0.0, 2.9, 0.0, 0.95, 1.9, 0.55, 1.0f, 0.96f, 0.82f, 0.42f);
        ellipsoid(p, 0.0, 1.0, 0.0, 1.25, 1.05, 0.8, 1.0f, 0.93f, 0.75f, 0.30f);

        // Head
        ellipsoid(p, 0.0, 5.25, 0.0, 0.55, 0.6, 0.55, 1.0f, 1.0f, 0.95f, 0.55f);

        // Eyes: bright white, with a soft glow around them
        double eyeRy = blink ? 0.05 : 0.10;
        for (int side = -1; side <= 1; side += 2) {
            double ex = 0.22 * side;
            ellipsoid(p, ex, 5.32, -0.5, 0.13, eyeRy, 0.05, 1.0f, 1.0f, 1.0f, 1.0f);
            ellipsoid(p, ex, 5.32, -0.5, 0.28, eyeRy * 2.2, 0.08, 1.0f, 1.0f, 1.0f, 0.22f);
        }

        // Wings: two sweeping sheets that beat slowly
        double flap = Math.sin(t * 0.12) * 0.8;
        for (int side = -1; side <= 1; side += 2) {
            wing(p, side, flap, 0.92f, 0.96f, 1.0f, 0.38f);
        }

        // Halo: an inner and an outer ring behind the head, swinging back and forth
        double swing = 0.9 * Math.sin(t * 0.035);
        torus(p, 0.0, 6.4, 1.2, 1.9, 0.085, swing, 1.0f, 1.0f, 0.85f, 0.9f);
        torus(p, 0.0, 6.4, 1.2, 2.7, 0.05, -0.7 * swing + 0.5, 0.9f, 0.95f, 1.0f, 0.6f);

        pose.popPose();
    }

    private static void ellipsoid(Painter p, double cx, double cy, double cz, double rx, double ry, double rz,
                                  float r, float g, float b, float a) {
        for (int i = 0; i < LAT; i++) {
            double p0 = Math.PI * i / LAT;
            double p1 = Math.PI * (i + 1) / LAT;
            for (int j = 0; j < LON; j++) {
                double t0 = 2 * Math.PI * j / LON;
                double t1 = 2 * Math.PI * (j + 1) / LON;
                Vec3 a0 = ellipPoint(cx, cy, cz, rx, ry, rz, p0, t0);
                Vec3 a1 = ellipPoint(cx, cy, cz, rx, ry, rz, p0, t1);
                Vec3 a2 = ellipPoint(cx, cy, cz, rx, ry, rz, p1, t1);
                Vec3 a3 = ellipPoint(cx, cy, cz, rx, ry, rz, p1, t0);
                p.quad(a0, a1, a2, a3, r, g, b, a);
            }
        }
    }

    private static Vec3 ellipPoint(double cx, double cy, double cz, double rx, double ry, double rz,
                                   double phi, double theta) {
        return new Vec3(cx + rx * Math.sin(phi) * Math.cos(theta),
                cy + ry * Math.cos(phi),
                cz + rz * Math.sin(phi) * Math.sin(theta));
    }

    private static void torus(Painter p, double cx, double cy, double cz, double major, double minor,
                              double angle, float r, float g, float b, float a) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        for (int i = 0; i < TORUS_SEG; i++) {
            double a0 = 2 * Math.PI * i / TORUS_SEG;
            double a1 = 2 * Math.PI * (i + 1) / TORUS_SEG;
            for (int j = 0; j < TORUS_TUBE; j++) {
                double b0 = 2 * Math.PI * j / TORUS_TUBE;
                double b1 = 2 * Math.PI * (j + 1) / TORUS_TUBE;
                Vec3 q0 = torusPoint(cx, cy, cz, major, minor, a0, b0, cos, sin);
                Vec3 q1 = torusPoint(cx, cy, cz, major, minor, a1, b0, cos, sin);
                Vec3 q2 = torusPoint(cx, cy, cz, major, minor, a1, b1, cos, sin);
                Vec3 q3 = torusPoint(cx, cy, cz, major, minor, a0, b1, cos, sin);
                p.quad(q0, q1, q2, q3, r, g, b, a);
            }
        }
    }

    private static Vec3 torusPoint(double cx, double cy, double cz, double major, double minor,
                                   double a, double b, double cos, double sin) {
        double ringR = major + minor * Math.cos(b);
        double x = ringR * Math.cos(a);
        double y = ringR * Math.sin(a);
        double z = minor * Math.sin(b);
        // turn the ring around the vertical axis by the swing angle
        double rx = x * cos + z * sin;
        double rz = -x * sin + z * cos;
        return new Vec3(cx + rx, cy + y, cz + rz);
    }

    /** A wing sheet: a grid that fans out from the shoulder and trails back. */
    private static void wing(Painter p, int side, double flap, float r, float g, float b, float a) {
        int spanSteps = 12;
        int widthSteps = 2;
        for (int i = 0; i < spanSteps; i++) {
            for (int j = 0; j < widthSteps; j++) {
                Vec3 q0 = wingPoint(side, flap, i / (double) spanSteps, j / (double) widthSteps);
                Vec3 q1 = wingPoint(side, flap, (i + 1) / (double) spanSteps, j / (double) widthSteps);
                Vec3 q2 = wingPoint(side, flap, (i + 1) / (double) spanSteps, (j + 1) / (double) widthSteps);
                Vec3 q3 = wingPoint(side, flap, i / (double) spanSteps, (j + 1) / (double) widthSteps);
                p.quad(q0, q1, q2, q3, r, g, b, a);
            }
        }
    }

    private static Vec3 wingPoint(int side, double flap, double u, double v) {
        double x = side * (0.6 + 3.4 * u);
        double y = 4.6 + 2.0 * Math.sin(Math.PI * 0.5 * u) + flap * 1.1 * u - 0.8 * v * u;
        double z = 0.6 + 1.6 * u * u + 0.25 * v;
        return new Vec3(x, y, z);
    }

    /** Writes quads into a translucent emissive buffer. Each quad is written both ways round, so it shows from either side. */
    private static final class Painter {
        private final VertexConsumer vc;
        private final Matrix4f m;

        Painter(VertexConsumer vc, Matrix4f m) {
            this.vc = vc;
            this.m = m;
        }

        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float r, float g, float bl, float al) {
            float f = al * 0.6f;
            vert(a, r, g, bl, f);
            vert(b, r, g, bl, f);
            vert(c, r, g, bl, f);
            vert(d, r, g, bl, f);
            vert(a, r, g, bl, f);
            vert(d, r, g, bl, f);
            vert(c, r, g, bl, f);
            vert(b, r, g, bl, f);
        }

        private void vert(Vec3 p, float r, float g, float b, float a) {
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
}
