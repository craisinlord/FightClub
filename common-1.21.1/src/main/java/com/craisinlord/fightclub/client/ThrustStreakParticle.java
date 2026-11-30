package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.combat.CombatEnchantments;
import com.craisinlord.fightclub.combat.WeaponKind;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ThrustStreakParticle extends TextureSheetParticle {
    private static final ResourceLocation SPRITE = ResourceLocation.withDefaultNamespace("glow");
    private static final float START = 0.8F, WIDTH = 0.05F, DROP = 0.35F, SIDE = 0.35F;
    private static final int LIFETIME = 7;

    private final Vec3 from;
    private final Vec3 to;

    private ThrustStreakParticle(ClientLevel level, Vec3 from, Vec3 to) {
        super(level, (from.x + to.x) * 0.5D, (from.y + to.y) * 0.5D, (from.z + to.z) * 0.5D);
        this.from = from;
        this.to = to;
        this.lifetime = LIFETIME;
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.xd = 0.0D;
        this.yd = 0.0D;
        this.zd = 0.0D;
        setColor(0.92F, 0.97F, 1.0F);
        setSprite(((TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES)).getSprite(SPRITE));
        setBoundingBox(new AABB(from, to).inflate(0.5D));
    }

    public static void thrust(Player player) {
        Minecraft client = Minecraft.getInstance();
        if (!(player.level() instanceof ClientLevel level) || !WeaponKind.of(player.getMainHandItem()).thrusts()) return;
        if (CombatEnchantments.level(player.getMainHandItem(), CombatEnchantments.REACH) <= 0) return;
        if (player == client.player && client.hitResult != null
                && client.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        if (player != client.player && GrassSwing.aimingAtSolidBlock(player)) return;
        Vec3 look = player.getViewVector(1.0F);
        Vec3 down = Vec3.directionFromRotation(player.getXRot() + 90.0F, player.getYRot());
        Vec3 side = look.cross(down).normalize().scale(player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -SIDE : SIDE);
        Vec3 eye = player.getEyePosition();
        Vec3 from = eye.add(look.scale(START)).add(down.scale(DROP)).add(side);
        double reach = player.entityInteractionRange();
        client.particleEngine.add(new ThrustStreakParticle(level, from, eye.add(look.scale(reach))));
    }

    @Override public void tick() {
        if (this.age++ >= this.lifetime) remove();
    }

    @Override public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        float t = (this.age + partialTick) / this.lifetime;
        float head = Mth.clamp(t / 0.35F, 0.0F, 1.0F);
        float tail = Mth.clamp((t - 0.3F) / 0.7F, 0.0F, 1.0F);
        head = 1.0F - (1.0F - head) * (1.0F - head);
        tail = tail * tail;
        if (head <= tail) return;
        Vec3 axis = this.to.subtract(this.from);
        Vec3 a = this.from.add(axis.scale(tail));
        Vec3 b = this.from.add(axis.scale(head));
        Vec3 cam = camera.getPosition();
        Vec3 mid = a.add(b).scale(0.5D);
        Vec3 side = axis.cross(mid.subtract(cam));
        if (side.lengthSqr() < 1.0E-8D) return;
        float fade = 1.0F - tail;
        Vec3 wa = side.normalize().scale(WIDTH * 0.35F);
        Vec3 wb = side.normalize().scale(WIDTH);
        float alpha = 0.6F * fade;
        int light = 0xF000F0;
        float u0 = getU0(), u1 = getU1(), v0 = getV0(), v1 = getV1();
        vertex(consumer, cam, a.subtract(wa), u0, v1, alpha, light);
        vertex(consumer, cam, a.add(wa), u0, v0, alpha, light);
        vertex(consumer, cam, b.add(wb), u1, v0, alpha, light);
        vertex(consumer, cam, b.subtract(wb), u1, v1, alpha, light);
        vertex(consumer, cam, b.subtract(wb), u1, v1, alpha, light);
        vertex(consumer, cam, b.add(wb), u1, v0, alpha, light);
        vertex(consumer, cam, a.add(wa), u0, v0, alpha, light);
        vertex(consumer, cam, a.subtract(wa), u0, v1, alpha, light);
    }

    private void vertex(VertexConsumer consumer, Vec3 cam, Vec3 at, float u, float v, float alpha, int light) {
        consumer.addVertex((float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z))
                .setUv(u, v).setColor(this.rCol, this.gCol, this.bCol, alpha).setLight(light);
    }

    @Override public int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public AABB getRenderBoundingBox(float partialTick) {
        return getBoundingBox();
    }
}
