package com.craisinlord.fightclub.fabric.dev;

import com.craisinlord.fightclub.client.DevFixesTest;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class FightClubDevFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(DevFixesTest::tick);
        ClientTickEvents.END_CLIENT_TICK.register(com.craisinlord.fightclub.client.DevPunchyTest::tick);
        ClientTickEvents.END_CLIENT_TICK.register(com.craisinlord.fightclub.client.DevShots::tick);
    }
}

