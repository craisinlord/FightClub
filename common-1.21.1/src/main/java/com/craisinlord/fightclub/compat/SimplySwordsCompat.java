package com.craisinlord.fightclub.compat;

import com.craisinlord.fightclub.combat.CombatPlatform;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class SimplySwordsCompat {
    public static final String MOD_ID = "simplyswords";
    private static final Map<Class<?>, Boolean> USABLE = new ConcurrentHashMap<>();
    private static Boolean loaded;

    private SimplySwordsCompat() {}

    public static boolean isLoaded() {
        if (loaded == null) loaded = CombatPlatform.isModLoaded(MOD_ID) && Gems.READY;
        return loaded;
    }

    public static boolean gemTakesUse(ItemStack stack) {
        return !stack.isEmpty() && isLoaded() && Gems.takeUse(stack);
    }

    private static final class Gems {
        private static java.util.Set<Class<?>> bases;
        private static Method component;
        private static Method active;
        private static Method runic;
        private static Method nether;
        private static final boolean READY = find();

        private static boolean find() {
            try {
                bases = java.util.Set.of(Class.forName("net.sweenus.simplyswords.power.GemPower"),
                        Class.forName("net.sweenus.simplyswords.power.RunicGemPower"),
                        Class.forName("net.sweenus.simplyswords.power.NetherGemPower"));
                Class<?> holder = Class.forName("net.sweenus.simplyswords.power.GemPowerComponent");
                component = Class.forName("net.sweenus.simplyswords.api.SimplySwordsAPI").getMethod("getComponent", ItemStack.class);
                active = Class.forName("net.sweenus.simplyswords.api.AwakeningApi").getMethod("areGemPowersActive", ItemStack.class);
                runic = holder.getMethod("runic");
                nether = holder.getMethod("nether");
                return true;
            } catch (ReflectiveOperationException | LinkageError exception) {
                org.slf4j.LoggerFactory.getLogger("fight_club/compat")
                        .warn("This Simply Swords version's gem powers can't be read, so Fight Club takes right-click on its runic weapons: {}", exception.toString());
                return false;
            }
        }

        static boolean takeUse(ItemStack stack) {
            try {
                Object powers = component.invoke(null, stack);
                return (usable(runic.invoke(powers)) || usable(nether.invoke(powers))) && (boolean) active.invoke(null, stack);
            } catch (ReflectiveOperationException exception) {
                return false;
            }
        }

        private static boolean usable(Object gem) {
            return gem != null && USABLE.computeIfAbsent(gem.getClass(), type -> {
                for (Class<?> at = type; at != null && !bases.contains(at); at = at.getSuperclass()) {
                    if (Arrays.stream(at.getDeclaredMethods()).anyMatch(method -> method.getName().equals("use") && method.getParameterCount() == 4)) return true;
                }
                return false;
            });
        }
    }
}
