package com.craisinlord.fightclub.neoforge;

import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.client.CombatClientPoses;
import com.craisinlord.fightclub.client.CombatInputClient;
import com.craisinlord.fightclub.client.CombatPoseConfig;
import com.craisinlord.fightclub.client.LongswordSweepParticle;
import com.craisinlord.fightclub.client.WeaponProjectileRenderer;
import com.craisinlord.fightclub.combat.CombatPosePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = FightClub.MOD_ID, dist = Dist.CLIENT)
public final class FightClubNeoForgeClient {
    private static final DependentDeferredRegister.EntityRenderers RENDERERS = DependentDeferredRegister.createEntityRenderers(FightClub.MOD_ID);

    private static final DependentDeferredRegister.ParticleProviders PARTICLE_PROVIDERS = DependentDeferredRegister.createParticleProviders(FightClub.MOD_ID);

    public FightClubNeoForgeClient(IEventBus modBus) {
        RENDERERS.registerRenderer(FightClubNeoForge.DAGGER_PROJECTILE, WeaponProjectileRenderer::new);
        RENDERERS.registerRenderer(FightClubNeoForge.SPEAR_PROJECTILE, WeaponProjectileRenderer::new);
        RENDERERS.register(modBus);
        PARTICLE_PROVIDERS.registerSpriteRegistration(FightClubNeoForge.LONGSWORD_SWEEP, LongswordSweepParticle.Provider::new);
        PARTICLE_PROVIDERS.register(modBus);
        modBus.addListener((RegisterClientPayloadHandlersEvent event) -> event.register(CombatPosePayload.TYPE,
                (payload, context) -> context.enqueueWork(() -> CombatClientPoses.handlePacket(payload))));
        modBus.addListener((RegisterClientPayloadHandlersEvent event) -> event.register(
                com.craisinlord.fightclub.combat.WeaponItemsPayload.TYPE,
                (payload, context) -> context.enqueueWork(payload::apply)));
        modBus.addListener((AddClientReloadListenersEvent event) -> event.addListener(CombatPoseConfig.ID, new CombatPoseConfig()));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> CombatInputClient.tick(Minecraft.getInstance()));
        com.craisinlord.fightclub.combat.CombatTooltips.setShiftSupplier(() -> Minecraft.getInstance().hasShiftDown());
        CombatInputClient.setSender(payload -> {
            if (Minecraft.getInstance().getConnection() != null) ClientPacketDistributor.sendToServer(payload);
        });
    }

}

