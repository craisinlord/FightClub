package com.craisinlord.fightclub.compat;

import com.craisinlord.fightclub.FightClub;
import com.craisinlord.fightclub.combat.CombatWeapons;

public final class VanillaBackportCompat {
    private static final String MAIN = "com.blackgear.vanillabackport.core.VanillaBackport";
    private static boolean warned;

    private VanillaBackportCompat() {}

    public static boolean copperToolset() {
        if (!CombatWeapons.backportSpears()) return false;
        try {
            Object config = Class.forName(MAIN).getField("COMMON_CONFIG").get(null);
            Object value = config.getClass().getField("hasCopperToolSet").get(config);
            return !Boolean.FALSE.equals(value.getClass().getMethod("get").invoke(value));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            if (!warned) {
                warned = true;
                FightClub.LOGGER.warn("Fight Club: couldn't read Vanilla Backport's has_copper_toolset option, keeping copper weapons: {}", exception.toString());
            }
            return true;
        }
    }
}
