package com.craisinlord.fightclub.compat;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.combat.CombatPlatform;

public final class MallardGuardCompat {
    public static final String MOD_ID = "mallardguard";
    private static Boolean loaded;

    private MallardGuardCompat() {}

    public static boolean isLoaded() {
        if (loaded == null) loaded = CombatPlatform.isModLoaded(MOD_ID);
        return loaded;
    }

    public static boolean swordBlocking() {
        return CombatConfig.enabled(CombatConfig.SWORD_BLOCKING)
                && (!isLoaded() || CombatConfig.enabled(CombatConfig.MALLARD_GUARD_SWORD_BLOCKING));
    }

    public static boolean longswordSpin() {
        return CombatConfig.enabled(CombatConfig.LONGSWORD_SPIN)
                && (!isLoaded() || CombatConfig.enabled(CombatConfig.MALLARD_GUARD_LONGSWORD_SPIN));
    }
}
