package dev.nookofthedead.gametest;

import static dev.nookofthedead.gametest.ZwGameTests.check;
import static dev.nookofthedead.gametest.ZwGameTests.test;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import dev.nookofthedead.ZwConfig;
import dev.nookofthedead.client.settings.SettingsModel;
import dev.nookofthedead.client.settings.ZwSettings;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The settings screen (2026-12-14): every setting of {@link ZwConfig} on it once, named and explained, its picture there,
 * and a number's steps within its range with its default among them. One added to the config and left out of {@link
 * ZwSettings} would be on NeoForge's own list only.
 */
final class SettingsScreenTests {
    static void register() {
        test("the_settings_screen_has_every_setting_once", 20, helper -> {
            Map<ModConfigSpec.ConfigValue<?>, Integer> shown = new IdentityHashMap<>();
            Language words = Language.getInstance();
            for (SettingsModel.Group group : ZwSettings.groups()) {
                check(helper, words.has("nookofthedead.settings.group." + group.id()) && words.has("nookofthedead.settings.group." + group.id() + ".desc"),
                        "the group " + group.id() + " has its name and line");
                there(helper, group.icon());
                for (SettingsModel.Opt opt : group.opts()) {
                    shown.merge(opt.value(), 1, Integer::sum);
                    check(helper, words.has(opt.key()) && words.has(opt.key() + ".tooltip"), opt.key() + " has its name and explanation");
                    there(helper, opt.icon());
                    if (opt.value().getSpec().getRange() == null) {
                        continue;
                    }
                    List<Double> steps = SettingsModel.steps(opt);
                    ModConfigSpec.Range<?> range = opt.value().getSpec().getRange();
                    check(helper, steps.contains(((Number) opt.value().getDefault()).doubleValue()), opt.key() + " can be put back: " + steps);
                    check(helper, steps.size() >= 2 && steps.getFirst() >= ((Number) range.getMin()).doubleValue()
                            && steps.getLast() <= ((Number) range.getMax()).doubleValue(), opt.key() + " keeps to its range: " + steps);
                }
            }
            List<ModConfigSpec.ConfigValue<?>> all = new ArrayList<>();
            collect(ZwConfig.SPEC.getValues(), all);
            check(helper, all.size() >= 5, "the config's settings read: " + all.size());
            for (ModConfigSpec.ConfigValue<?> value : all) {
                check(helper, shown.getOrDefault(value, 0) == 1, String.join(".", value.getPath()) + " is shown " + shown.getOrDefault(value, 0) + " times");
            }
            helper.succeed();
        });
    }

    /** A row's picture: an item by its id, or a potion's bottle ("potion/" before the potion's). */
    private static void there(net.minecraft.gametest.framework.GameTestHelper helper, String icon) {
        check(helper, icon.startsWith("potion/") ? BuiltInRegistries.POTION.containsKey(Identifier.parse(icon.substring(7)))
                : BuiltInRegistries.ITEM.containsKey(Identifier.parse(icon)), "no such picture: " + icon);
    }

    private static void collect(UnmodifiableConfig values, List<ModConfigSpec.ConfigValue<?>> out) {
        for (Object value : values.valueMap().values()) {
            if (value instanceof ModConfigSpec.ConfigValue<?> one) {
                out.add(one);
            } else if (value instanceof UnmodifiableConfig inner) {
                collect(inner, out);
            }
        }
    }
}
