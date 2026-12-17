package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.combat.CombatVanillaRules;
import com.craisinlord.fightclub.compat.BetterCombatCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;

public final class DualWieldClient {
    private static boolean offNext;

    private DualWieldClient() {}

    public static InteractionHand attackHand(Minecraft client, InteractionHand hand) {
        if (client.player == null || BetterCombatCompat.isLoaded() || !CombatVanillaRules.dualWielding(client.player)) {
            if (offNext) CombatInputClient.sendDualNext(false);
            offNext = false;
            return hand;
        }
        if (hand != InteractionHand.MAIN_HAND || client.hitResult != null && client.hitResult.getType() == HitResult.Type.BLOCK) return hand;
        InteractionHand swing = offNext ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        offNext = !offNext;
        CombatInputClient.sendDualNext(offNext);
        return swing;
    }
}

