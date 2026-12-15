package dev.nookofthedead.client.settings;

import dev.nookofthedead.ZwConfig;
import dev.nookofthedead.client.settings.SettingsModel.Group;
import dev.nookofthedead.client.settings.SettingsModel.Opt;
import dev.nookofthedead.client.settings.SettingsModel.Scope;
import dev.nookofthedead.client.settings.SettingsModel.Unit;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * What the settings screen shows ({@code client.gui.ZwConfigScreen}): every one of {@link ZwConfig}'s, in one group and
 * with no headings - there are five, and on the smallest screen all five are seen at once. No client class here: the
 * GameTests read it on a server.
 */
public final class ZwSettings {
    private ZwSettings() {}

    private static Opt world(ModConfigSpec.ConfigValue<?> value, String icon, Unit unit) {
        return new Opt(value, ZwConfig.SPEC, Scope.WORLD, icon, unit);
    }

    public static List<Group> groups() {
        return List.of(new Group("fallen", "minecraft:zombie_head", List.of(
                world(ZwConfig.CROWD, "nookofthedead:mutated_zombie_spawn_egg", Unit.PLAIN),
                world(ZwConfig.MIRRORS_SMASHED, "nookworks:if_mirror", Unit.PLAIN),
                world(ZwConfig.SUPPRESSANT_MINUTES, "potion/nookofthedead:suppressant", Unit.MINUTES),
                world(ZwConfig.SUPPRESSANT_FINDS, "minecraft:chest", Unit.PLAIN),
                world(ZwConfig.ELYTRA_IN_THE_IF, "minecraft:elytra", Unit.PLAIN))));
    }
}
