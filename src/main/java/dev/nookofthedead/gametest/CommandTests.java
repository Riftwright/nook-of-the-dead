package dev.nookofthedead.gametest;

import static dev.nookofthedead.gametest.ZwGameTests.check;
import static dev.nookofthedead.gametest.ZwGameTests.test;

import java.util.List;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ParseContext;

/**
 * The mod's commands are on the server (26.4): NeoForge's first 26.4 build never fired {@code RegisterCommandsEvent}, and
 * 26.4's command tree refuses Brigadier's own argument types, so a command can be missing or stop the server at start.
 * Lines are parsed through the server's own tree, not run (as Nookworks' {@code stopgap_our_commands_are_on_the_server}).
 */
final class CommandTests {
    static void register() {
        test("our_commands_are_on_the_server", helper -> {
            Commands server = helper.getLevel().getServer().getCommands();
            CommandSourceStack source = helper.getLevel().getServer().createCommandSourceStack();
            for (String line : List.of("nzw roll", "nzw diary 1", "nzw capgo 0 0 90", "nzw film opening", "nzwbench tick 5")) {
                try {
                    server.parseBox().parse(line, ParseContext.of(source)).unpack();
                } catch (CommandSyntaxException e) {
                    check(helper, false, "the server takes \"" + line + "\": " + e.getMessage());
                }
            }
            boolean refused;
            try {
                server.parseBox().parse("nzw no_such_part", ParseContext.of(source)).unpack();
                refused = false;
            } catch (CommandSyntaxException e) {
                refused = true;
            }
            check(helper, refused, "control: the server refuses a line it has no command for");
            helper.succeed();
        });
    }

    private CommandTests() {}
}
