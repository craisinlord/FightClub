package com.craisinlord.fightclub.client;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.combat.WeaponKind;
import com.craisinlord.fightclub.compat.PunchyCompat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;

public final class PunchyHands {
    private static final long RELEASE_TICKS = 6L;
    private static boolean wasThrowing;
    private static long released = Long.MIN_VALUE / 2;

    private static boolean drawing;

    private PunchyHands() {}

    public static void setDrawing(boolean active) {
        drawing = active;
    }

    public static boolean drawing() {
        return drawing && PunchyCompat.isLoaded();
    }

    public static boolean takesOver(Player player, float partialTick) {
        if (!PunchyCompat.isLoaded() || PunchyCompat.ownsFirstPerson() || player.isScoping()
                || !CombatConfig.enabled(CombatConfig.ANIMATIONS)) return false;
        long now = player.level().getGameTime();
        boolean throwing = throwing(player);
        if (wasThrowing && !throwing) released = now;
        wasThrowing = throwing;
        if (throwing || now - released < RELEASE_TICKS) return true;
        if (CombatClientPoses.spearChargeTicks(player, partialTick) >= 0.0F) return true;
        CombatClientPoses.View view = CombatClientPoses.view(player, partialTick);
        return view != null && (view.spin() > 0.0F || view.recoil() > 0.0F || view.bash() > 0.0F
                || (view.amount() > 0.0F && view.pose() != CombatPose.NONE && view.pose() != CombatPose.SPEAR_LOWERED));
    }

    private static boolean throwing(Player player) {
        if (!player.isUsingItem() || player.getUsedItemHand() != InteractionHand.MAIN_HAND) return false;
        ItemStack stack = player.getMainHandItem();
        if (stack.getUseAnimation() != UseAnim.SPEAR) return false;
        WeaponKind kind = WeaponKind.of(stack);
        return kind == WeaponKind.DAGGER || kind == WeaponKind.SPEAR || kind == WeaponKind.TRIDENT;
    }
}
