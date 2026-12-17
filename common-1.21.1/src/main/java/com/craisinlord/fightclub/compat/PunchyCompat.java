package com.craisinlord.fightclub.compat;

import com.craisinlord.fightclub.CombatConfig;
import com.craisinlord.fightclub.combat.CombatPlatform;

public final class PunchyCompat {
    public static final String MOD_ID = "punchy";
    private static Boolean loaded;

    private PunchyCompat() {}

    public static boolean isLoaded() {
        if (loaded == null) loaded = CombatPlatform.isModLoaded(MOD_ID);
        return loaded;
    }

    public static boolean ownsFirstPerson() {
        return isLoaded() && !CombatConfig.enabled(CombatConfig.PUNCHY_SPECIAL_POSES);
    }

    public static boolean ownsSwings() {
        return isLoaded();
    }
}
