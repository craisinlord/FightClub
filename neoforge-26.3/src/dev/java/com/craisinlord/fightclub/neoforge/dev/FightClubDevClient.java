package com.craisinlord.fightclub.neoforge.dev;

import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.client.DevFixesTest;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = FightClub.MOD_ID, dist = Dist.CLIENT)
public final class FightClubDevClient {
    public FightClubDevClient() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> {
            DevFixesTest.tick(Minecraft.getInstance());
            com.craisinlord.fightclub.client.DevPunchyTest.tick(Minecraft.getInstance());
            com.craisinlord.fightclub.client.DevShots.tick(Minecraft.getInstance());
        });
    }
}
