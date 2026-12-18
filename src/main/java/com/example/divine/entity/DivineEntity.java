package com.example.divine.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.AABB;
import com.example.divine.network.DivineNetwork;
import com.example.divine.network.HeavenPacket;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Divine: descends from the sky while a ring grows above it. Then it stands with its halo
 * and glowing eyes, drops falling eyes from the sky, and casts attacks from a list of six.
 */
public class DivineEntity extends Monster {

    public static final int RIFT = 0;
    public static final int GAZE = 1;
    public static final int CHRONO = 2;
    public static final int COLLAPSE = 3;
    public static final int BEAM = 4;
    public static final int ANNIHILATION = 5;
    private static final int[] NORMAL_ATTACKS = {RIFT, GAZE, CHRONO, COLLAPSE, BEAM};
    private static final int[] DURATION = {60, 80, 80, 200, 100, 60};

    private static final int DESCENT_TICKS = 140;
    private static final double SKY = 80.0D;
    private static final double TELEPORT_LIMIT = 30_000_000.0D;
    private static final int HEAVEN_TICKS = 240;
    private static final Vector3f GOLD = new Vector3f(1.0F, 0.84F, 0.2F);
    private static final Vector3f BLUE = new Vector3f(0.3F, 0.7F, 1.0F);
    private static final Vector3f WHITE = new Vector3f(1.0F, 1.0F, 1.0F);
    private static final Vector3f[] PALETTE = {GOLD, BLUE, WHITE};

    private final Level spawnLevel;
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.literal("DIVINE").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
            BossEvent.BossBarColor.YELLOW,
            BossEvent.BossBarOverlay.NOTCHED_20);

    private boolean descended = false;
    private boolean started = false;
    private int descentTicks = 0;
    private double groundY;
    private double descentX;
    private double descentZ;
    private int attackTimer = 100;
    private int attackCount = 0;
    private int currentAttack = -1;
    private int attackTicks = 0;
    private double anchorX;
    private double anchorY;
    private double anchorZ;
    private double beamAngle = 0.0D;
    private final List<Entity> frozen = new ArrayList<>();
    private final List<Star> stars = new ArrayList<>();

    /** A falling eye, dropping from the sky at a random spot around Divine. */
    private static final class Star {
        double x;
        double y;
        double z;
        double groundY;
    }

    public DivineEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.spawnLevel = level;
        this.moveControl = new FlyingMoveControl(this, 10, true);
        this.navigation = new FlyingPathNavigation(this, level);
        this.xpReward = 0;
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.4D)
                .add(Attributes.FLYING_SPEED, 0.6D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new MoveTowardsTargetGoal(this, 0.8D, 40.0F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void checkDespawn() {
        // never despawns
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** Cannot be hurt while it is still descending. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return descended && super.hurt(source, amount);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Descended", this.descended);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.descended = tag.getBoolean("Descended");
    }

    public static DamageSource src(LivingEntity owner) {
        return owner.damageSources().mobAttack(owner);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(this.spawnLevel instanceof ServerLevel server)) {
            return;
        }

        for (ServerPlayer player : server.players()) {
            this.bossEvent.addPlayer(player);
        }
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());

        if (!descended) {
            descend(server);
            return;
        }

        if (this.tickCount % 15 == 0) {
            coloredBolt(server);
        }
        fallingEyes(server);
        glow(server);

        LivingEntity target = this.getTarget();
        boolean fighting = target != null && target.isAlive();

        if (currentAttack >= 0) {
            runAttack(server);
            attackTicks++;
            if (attackTicks >= DURATION[currentAttack]) {
                currentAttack = -1;
                attackTimer = 100 + this.random.nextInt(100);
            }
        } else if (fighting) {
            attackTimer--;
            if (attackTimer <= 0) {
                startAttack(target);
            }
        }
    }

    private void startAttack(LivingEntity target) {
        if (attackCount >= 3) {
            currentAttack = ANNIHILATION;
            attackCount = 0;
        } else {
            currentAttack = NORMAL_ATTACKS[this.random.nextInt(NORMAL_ATTACKS.length)];
            attackCount++;
        }
        attackTicks = 0;
        anchorX = target.getX();
        anchorY = target.getY();
        anchorZ = target.getZ();
    }

    private void runAttack(ServerLevel server) {
        switch (currentAttack) {
            case RIFT -> rift(server);
            case GAZE -> gaze(server);
            case CHRONO -> chrono(server);
            case COLLAPSE -> collapse(server);
            case BEAM -> beam(server);
            case ANNIHILATION -> annihilation(server);
            default -> {
            }
        }
    }

    // ---------------------------------------------------------------
    // Descent from the sky
    // ---------------------------------------------------------------

    private void descend(ServerLevel server) {
        if (!started) {
            started = true;
            this.setNoAi(true);
            sendHeaven(server);
            groundY = this.getY();
            descentX = this.getX();
            descentZ = this.getZ();
            this.setPos(descentX, groundY + SKY, descentZ);
            server.playSound(null, descentX, groundY + SKY, descentZ,
                    SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 4.0F, 0.5F);
        }
        double t = Math.min(1.0D, (double) descentTicks / DESCENT_TICKS);
        double eased = 1.0D - Math.pow(1.0D - t, 3.0D);
        this.setPos(descentX, groundY + SKY * (1.0D - eased), descentZ);
        this.setDeltaMovement(Vec3.ZERO);

        ring(server, groundY + SKY, descentX, descentZ, 6.0D + 40.0D * t, 48);
        if (descentTicks % 3 == 0) {
            coloredBolt(server);
        }

        descentTicks++;
        if (descentTicks >= DESCENT_TICKS) {
            descended = true;
            this.setPos(descentX, groundY, descentZ);
            this.setNoAi(false);
            server.playSound(null, descentX, groundY, descentZ,
                    SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 5.0F, 0.6F);
        }
    }

    // ---------------------------------------------------------------
    // Falling eyes: they drop at random around Divine and open on impact
    // ---------------------------------------------------------------

    private void fallingEyes(ServerLevel server) {
        if (this.tickCount % 8 == 0 && stars.size() < 30) {
            double a = this.random.nextDouble() * Math.PI * 2.0D;
            double r = this.random.nextDouble() * 40.0D;
            Star s = new Star();
            s.x = this.getX() + Math.cos(a) * r;
            s.z = this.getZ() + Math.sin(a) * r;
            s.groundY = this.getY();
            s.y = s.groundY + 60.0D;
            stars.add(s);
        }
        Iterator<Star> it = stars.iterator();
        while (it.hasNext()) {
            Star s = it.next();
            s.y -= 2.5D;
            for (int k = 0; k < 6; k++) {
                server.sendParticles(ParticleTypes.END_ROD, s.x, s.y + k * 1.2D, s.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            if (s.y <= s.groundY + 1.0D) {
                impact(server, s);
                it.remove();
            }
        }
    }

    private void impact(ServerLevel server, Star s) {
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI * 2.0D / 12.0D;
            server.sendParticles(ParticleTypes.END_ROD,
                    s.x + Math.cos(a) * 1.2D, s.groundY + 1.5D + Math.sin(a) * 0.6D, s.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        server.sendParticles(ParticleTypes.ENCHANT, s.x, s.groundY + 1.5D, s.z, 3, 0.2D, 0.2D, 0.2D, 0.0D);
        AABB box = new AABB(s.x - 1.8D, s.groundY, s.z - 1.8D, s.x + 1.8D, s.groundY + 3.5D, s.z + 1.8D);
        for (LivingEntity l : server.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive())) {
            l.hurt(src(this), 4.0F);
        }
    }

    // ---------------------------------------------------------------
    // The six attacks
    // ---------------------------------------------------------------

    /** Reality Rift: cracks spread over the ground, then shatter for 30 damage in a 4-block radius. */
    private void rift(ServerLevel server) {
        if (attackTicks < 40) {
            for (int k = 0; k < 6; k++) {
                double a = k * Math.PI / 3.0D + attackTicks * 0.05D;
                double len = 1.0D + 5.0D * attackTicks / 40.0D;
                for (int s = 1; s <= 6; s++) {
                    double d = len * s / 6.0D;
                    server.sendParticles(ParticleTypes.END_ROD,
                            anchorX + Math.cos(a) * d, anchorY + 0.1D, anchorZ + Math.sin(a) * d, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                }
            }
        } else if (attackTicks == 40) {
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, anchorX, anchorY + 0.5D, anchorZ, 2, 1.0D, 0.5D, 1.0D, 0.0D);
            AABB box = new AABB(anchorX - 4, anchorY - 2, anchorZ - 4, anchorX + 4, anchorY + 6, anchorZ + 4);
            for (LivingEntity l : server.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive())) {
                l.hurt(src(this), 30.0F);
            }
        }
    }

    /** Gaze of Oblivion: a huge eye opens in front of Divine. Anyone looking straight at it takes damage and Wither. */
    private void gaze(ServerLevel server) {
        if (attackTicks == 0) {
            server.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 4.0F, 0.5F);
        }
        double yaw = Math.toRadians(this.getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double cx = this.getX() + fx * 6.0D;
        double cy = this.getY() + 6.0D;
        double cz = this.getZ() + fz * 6.0D;
        double rx = -fz;
        double rz = fx;
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI * 2.0D / 16.0D;
            server.sendParticles(ParticleTypes.END_ROD,
                    cx + rx * Math.cos(a) * 2.5D, cy + Math.sin(a) * 1.2D, cz + rz * Math.cos(a) * 2.5D,
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        server.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 3, 0.1D, 0.1D, 0.1D, 0.0D);

        if (attackTicks == DURATION[GAZE] - 1) {
            Vec3 divine = this.position().add(0.0D, 5.0D, 0.0D);
            for (ServerPlayer player : server.players()) {
                if (player.distanceToSqr(this) > 40.0D * 40.0D) {
                    continue;
                }
                Vec3 toDivine = divine.subtract(player.getEyePosition()).normalize();
                if (player.getViewVector(1.0F).dot(toDivine) > 0.6D) {
                    player.hurt(src(this), 10.0F);
                    player.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                }
            }
        }
    }

    /** Chrono-Wipe: everything within 24 blocks stops moving, then takes heavy damage. */
    private void chrono(ServerLevel server) {
        if (attackTicks == 0) {
            frozen.clear();
            AABB box = this.getBoundingBox().inflate(24.0D);
            for (Entity e : server.getEntitiesOfClass(Entity.class, box,
                    e2 -> e2 != this && !(e2 instanceof Player) && !e2.isRemoved())) {
                frozen.add(e);
                if (e instanceof Mob mob) {
                    mob.setNoAi(true);
                }
            }
        }
        for (Entity e : frozen) {
            if (!e.isRemoved()) {
                e.setDeltaMovement(Vec3.ZERO);
            }
        }
        double spin = attackTicks * 0.2D;
        ring(server, this.getY() + 1.0D, this.getX(), this.getZ(), 3.0D, 16 + (int) (spin % 1.0D));

        if (attackTicks == DURATION[CHRONO] - 1) {
            for (Entity e : frozen) {
                if (e.isRemoved()) {
                    continue;
                }
                if (e instanceof LivingEntity l) {
                    l.hurt(src(this), 40.0F);
                }
                if (e instanceof Mob mob) {
                    mob.setNoAi(false);
                }
            }
            frozen.clear();
        }
    }

    /** Dimensional Collapse: a dark sphere shrinks around Divine. At the end it bursts for 40 damage near the centre. */
    private void collapse(ServerLevel server) {
        if (attackTicks % 2 == 0) {
            double r = 40.0D * (1.0D - attackTicks / 200.0D) + 2.0D;
            sphere(server, this.getX(), this.getY() + 5.0D, this.getZ(), r, 72);
        }
        if (attackTicks == DURATION[COLLAPSE] - 1) {
            AABB box = this.getBoundingBox().inflate(3.0D);
            for (LivingEntity l : server.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive())) {
                l.hurt(src(this), 40.0F);
            }
            ring(server, this.getY() + 0.2D, this.getX(), this.getZ(), 30.0D, 64);
        }
    }

    /** Glitch Beam: a line that sweeps around Divine. Anything within 1.2 blocks of the line takes damage. */
    private void beam(ServerLevel server) {
        beamAngle += 0.05D;
        Vec3 head = this.position().add(0.0D, 6.0D, 0.0D);
        Vec3 dir = new Vec3(Math.cos(beamAngle), -0.1D, Math.sin(beamAngle)).normalize();
        Vec3 end = head.add(dir.scale(48.0D));
        for (double s = 0.0D; s <= 48.0D; s += 2.0D) {
            Vec3 p = head.add(dir.scale(s));
            server.sendParticles(this.random.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT,
                    p.x, p.y, p.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
        }
        if (attackTicks % 5 == 0) {
            AABB box = new AABB(head, end).inflate(2.0D);
            for (LivingEntity l : server.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive())) {
                if (distanceToSegment(l.position().add(0.0D, l.getBbHeight() / 2.0D, 0.0D), head, end) < 1.2D) {
                    l.hurt(src(this), 6.0F);
                }
            }
        }
    }

    /** Annihilation: light is drawn into a point, then everything in 48 blocks is erased. Players are not spared. */
    private void annihilation(ServerLevel server) {
        if (attackTicks < 40) {
            double r = 30.0D * (1.0D - attackTicks / 40.0D);
            sphere(server, this.getX(), this.getY() + 5.0D, this.getZ(), r, 60);
            if (attackTicks % 8 == 0) {
                server.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 3.0F, 0.4F + attackTicks * 0.01F);
            }
        } else if (attackTicks == 40) {
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 5.0D, this.getZ(),
                    4, 3.0D, 3.0D, 3.0D, 0.0D);
            AABB box = this.getBoundingBox().inflate(48.0D);
            for (LivingEntity l : server.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive())) {
                l.hurt(src(this), Float.MAX_VALUE);
            }
            for (Entity e : server.getEntitiesOfClass(Entity.class, box,
                    e2 -> e2 != this && !(e2 instanceof LivingEntity) && !(e2 instanceof Player))) {
                e.discard();
            }
        }
    }

    // ---------------------------------------------------------------
    // Visual helpers
    // ---------------------------------------------------------------

    private void glow(ServerLevel server) {
        if (this.tickCount % 2 != 0) {
            return;
        }
        double yaw = Math.toRadians(this.getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double rx = -fz;
        double rz = fx;
        double hx = getX() + fx * 0.8D;
        double hy = getY() + 5.3D;
        double hz = getZ() + fz * 0.8D;
        for (int side = -1; side <= 1; side += 2) {
            server.sendParticles(ParticleTypes.END_ROD,
                    hx + rx * 0.35D * side, hy, hz + rz * 0.35D * side, 2, 0.02D, 0.02D, 0.02D, 0.0D);
        }
    }

    private static void ring(ServerLevel server, double y, double cx, double cz, double radius, int count) {
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2.0D / count;
            server.sendParticles(ParticleTypes.END_ROD,
                    cx + Math.cos(a) * radius, y, cz + Math.sin(a) * radius, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /** Points spread evenly over a sphere (golden spiral), drawn as dark ink. */
    private static void sphere(ServerLevel server, double cx, double cy, double cz, double radius, int count) {
        double golden = Math.PI * (3.0D - Math.sqrt(5.0D));
        for (int i = 0; i < count; i++) {
            double y = 1.0D - 2.0D * (i + 0.5D) / count;
            double r = Math.sqrt(1.0D - y * y);
            double theta = i * golden;
            server.sendParticles(ParticleTypes.SQUID_INK,
                    cx + radius * r * Math.cos(theta), cy + radius * y, cz + radius * r * Math.sin(theta),
                    1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /** Tells every player in this level that the heavens are open for HEAVEN_TICKS. */
    private void sendHeaven(ServerLevel server) {
        long end = server.getGameTime() + HEAVEN_TICKS;
        for (ServerPlayer player : server.players()) {
            DivineNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new HeavenPacket(end));
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, HEAVEN_TICKS - 40, 30));
            player.connection.send(new ClientboundSetTitleTextPacket(
                    Component.literal("DIVINE IS COMING TO WORLD").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
            player.connection.send(new ClientboundSetSubtitleTextPacket(
                    Component.literal("ERROR 0x7FFFFFFF : THE WORLD AWAITS JUDGEMENT").withStyle(ChatFormatting.YELLOW)));
        }
    }

    /** A jagged lightning bolt from the sky, drawn as gold, blue or white dust particles. */
    private void coloredBolt(ServerLevel server) {
        double a = this.random.nextDouble() * Math.PI * 2.0D;
        double d = this.random.nextDouble() * 48.0D;
        double x = this.getX() + Math.cos(a) * d;
        double z = this.getZ() + Math.sin(a) * d;
        double top = groundY + 90.0D;
        double jx = 0.0D;
        double jz = 0.0D;
        for (int i = 0; i <= 40; i++) {
            double y = top - i * (90.0D / 40.0D);
            jx = (jx + (this.random.nextDouble() - 0.5D) * 0.8D) * 0.85D;
            jz = (jz + (this.random.nextDouble() - 0.5D) * 0.8D) * 0.85D;
            Vector3f color = PALETTE[this.random.nextInt(PALETTE.length)];
            server.sendParticles(new DustParticleOptions(color, 1.4F),
                    x + jx, y, z + jz, 2, 0.05D, 0.05D, 0.05D, 0.0D);
        }
        strike(server, x, groundY, z);
    }

    private void strike(ServerLevel server, double x, double y, double z) {
        var bolt = EntityType.LIGHTNING_BOLT.create(server);
        if (bolt != null) {
            bolt.moveTo(x, y, z);
            bolt.setVisualOnly(true);
            server.addFreshEntity(bolt);
        }
    }

    /** Distance from point p to the line segment ab, computed with plain vector maths. */
    public static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = p.subtract(a).dot(ab) / ab.lengthSqr();
        t = Math.max(0.0D, Math.min(1.0D, t));
        return p.distanceTo(a.add(ab.scale(t)));
    }
}
