package ladysnake.mouthminigame.common.castle;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KingsRequiemDebugCommandTest {
    private static final String NPC = "krdebug npc 8eafb517-1679-4149-847a-35b885520854";
    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();

    @BeforeEach
    void register() {
        dispatcher.register(KingsRequiemDebugCommand.command());
    }

    @Test
    void debugCommandsRequireOperatorPermission() {
        assertFalse(isExecutable(NPC + " gender female", 1));
        assertTrue(isExecutable(NPC + " gender female", 2));
    }

    @Test
    void variantsAndPregnancyAgeLimitsArePartOfTheCommandGrammar() {
        assertTrue(isExecutable(NPC + " gender male", 2));
        assertTrue(isExecutable(NPC + " gender auto", 2));
        assertFalse(isExecutable(NPC + " gender other", 2));
        assertTrue(isExecutable(NPC + " pregnancy age 0", 2));
        assertTrue(isExecutable(NPC + " pregnancy age 168", 2));
        assertFalse(isExecutable(NPC + " pregnancy age 169", 2));
        assertTrue(isExecutable(NPC + " relationship Tester bond 85", 2));
        assertTrue(isExecutable(NPC + " inventory", 2));
        assertFalse(isExecutable(NPC + " inventory", 1));
    }

    private boolean isExecutable(String command, int permissionLevel) {
        var source = new CommandSourceStack(CommandSource.NULL, Vec3.ZERO, Vec2.ZERO, null, permissionLevel,
            "Tester", Component.literal("Tester"), null, null);
        var parse = dispatcher.parse(command, source);
        return !parse.getReader().canRead() && parse.getContext().getCommand() != null;
    }
}
