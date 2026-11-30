package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.combat.CombatEnchantments;
import com.craisinlord.fightclub.combat.WeaponKind;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class ThrustStreakParticle extends SingleQuadParticle {
    private static final Identifier SPRITE = Identifier.withDefaultNamespace("glow");
    private static final float START = 0.8F, WIDTH = 0.05F, DROP = 0.35F, SIDE = 0.35F, SPACING = 0.6F, ALPHA = 0.35F;
    private static final int LIFETIME = 7;

    private final Vec3 from;
    private final Vec3 to;

    private ThrustStreakParticle(ClientLevel level, Vec3 from, Vec3 to, TextureAtlasSprite sprite) {
        super(level, (from.x + to.x) * 0.5D, (from.y + to.y) * 0.5D, (from.z + to.z) * 0.5D, sprite);
        this.from = from;
        this.to = to;
        this.lifetime = LIFETIME;
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.xd = 0.0D;
        this.yd = 0.0D;
        this.zd = 0.0D;
        setColor(0.92F, 0.97F, 1.0F);
        setBoundingBox(new AABB(from, to).inflate(0.5D));
    }

    public static void thrust(Player player) {
        Minecraft client = Minecraft.getInstance();
        if (!(player.level() instanceof ClientLevel level) || !WeaponKind.of(player.getMainHandItem()).thrusts()) return;
        if (CombatEnchantments.level(player.getMainHandItem(), CombatEnchantments.REACH) <= 0) return;
        if (player == client.player && client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK) return;
        if (player != client.player && GrassSwing.aimingAtSolidBlock(player)) return;
        TextureAtlasSprite sprite = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(SPRITE);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 down = Vec3.directionFromRotation(player.getXRot() + 90.0F, player.getYRot());
        Vec3 side = look.cross(down).normalize().scale(player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? -SIDE : SIDE);
        Vec3 eye = player.getEyePosition();
        Vec3 from = eye.add(look.scale(START)).add(down.scale(DROP)).add(side);
        double reach = player.entityInteractionRange();
        client.particleEngine.add(new ThrustStreakParticle(level, from, eye.add(look.scale(reach)), sprite));
    }

    @Override public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) remove();
    }

    @Override public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
        float t = (this.age + partialTick) / this.lifetime;
        float head = Mth.clamp(t / 0.35F, 0.0F, 1.0F);
        float tail = Mth.clamp((t - 0.3F) / 0.7F, 0.0F, 1.0F);
        head = 1.0F - (1.0F - head) * (1.0F - head);
        tail = tail * tail;
        if (head <= tail) return;
        Vec3 axis = this.to.subtract(this.from);
        double length = axis.length();
        if (length < 1.0E-4D) return;
        Quaternionf facing = new Quaternionf();
        getFacingCameraMode().setRotation(facing, camera, partialTick);
        Vec3 cam = camera.position();
        setAlpha(ALPHA * (1.0F - tail));
        double along = tail * length;
        double end = head * length;
        while (along <= end) {
            float s = (float) ((along / length - tail) / (head - tail));
            this.quadSize = WIDTH * (0.35F + 0.65F * s);
            Vec3 at = this.from.add(axis.scale(along / length));
            extractRotatedQuad(state, facing, (float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z), partialTick);
            along += Math.max(0.005D, this.quadSize * SPACING);
        }
    }

    @Override public int getLightCoords(float partialTick) {
        return 0xF000F0;
    }

    @Override protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }
}
