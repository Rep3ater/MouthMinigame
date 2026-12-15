package ladysnake.mouthminigame.common.castle;

import java.util.function.Supplier;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import ladysnake.mouthminigame.common.entity.MouthEntities;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class CastleCommand {
    private static final String KEY = "command.kingsrequiem.castle.";
    private static final int MAX_TRANSFER = 64;

    public enum Staff {
        KNIGHT("knight", 16, MouthEntities.KNIGHT),
        MAID("maid", 8, MouthEntities.MAID),
        CITIZEN("citizen", 4, MouthEntities.BAAL_CITIZEN);

        public final String key;
        public final int cost;
        private final Supplier<? extends EntityType<? extends DialogueNpc>> type;

        Staff(String key, int cost, Supplier<? extends EntityType<? extends DialogueNpc>> type) {
            this.key = key;
            this.cost = cost;
            this.type = type;
        }
    }

    private CastleCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        var security = Commands.literal("security");
        for (CastleReign.Policy policy : CastleReign.Policy.values()) {
            security.then(Commands.literal(policy.key).executes(ctx -> setPolicy(ctx.getSource(), policy)));
        }
        var buy = Commands.literal("buy");
        for (Staff staff : Staff.values()) {
            buy.then(Commands.literal(staff.key).executes(ctx -> buyStaff(ctx.getSource(), staff)));
        }
        var color = Commands.literal("color").executes(ctx -> showColors(ctx.getSource()));
        for (DyeColor dye : DyeColor.values()) {
            color.then(Commands.literal(dye.getName()).executes(ctx -> setColor(ctx.getSource(), dye)));
        }
        return Commands.literal("castle")
            .executes(ctx -> showCourt(ctx.getSource()))
            .then(Commands.literal("setowner").requires(source -> source.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player()).executes(ctx ->
                    setOwner(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
            .then(security)
            .then(buy)
            .then(color)
            .then(Commands.literal("treasury")
                .then(Commands.literal("deposit").then(Commands.argument("amount",
                    IntegerArgumentType.integer(1, MAX_TRANSFER)).executes(ctx ->
                    transfer(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "amount"), true))))
                .then(Commands.literal("withdraw").then(Commands.argument("amount",
                    IntegerArgumentType.integer(1, MAX_TRANSFER)).executes(ctx ->
                    transfer(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "amount"), false)))));
    }

    private static int showCourt(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CastleReign.Court court = requireCourt(player, false);
        CastleManagement.send(player, court, true, Component.empty());
        return 1;
    }

    private static int setOwner(CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        BlockPos throne = CastleReign.get(level).assignNearest(level, source.getPosition(), player);
        if (throne == null) throw error("no_nearby_throne");
        source.sendSuccess(() -> Component.translatable(KEY + "owner_assigned", player.getName(),
            throne.getX(), throne.getY(), throne.getZ()), true);
        return 1;
    }

    static void handle(ServerPlayer player, CastleManagement.Request request) {
        CastleReign.Court court = CastleReign.get(player.serverLevel()).courtAt(player.blockPosition());
        if (court == null || !court.throne.equals(request.throne())
            || !player.level().dimension().location().equals(request.dimension())) {
            CastleManagement.unavailable(player, request, Component.translatable(KEY + "no_court"));
            return;
        }
        CommandSourceStack source = player.createCommandSourceStack().withSuppressedOutput();
        try {
            switch (request.action()) {
                case "buy" -> {
                    for (Staff staff : Staff.values()) {
                        if (staff.key.equals(request.option())) {
                            buyStaff(source, staff);
                            return;
                        }
                    }
                }
                case "security" -> {
                    for (CastleReign.Policy policy : CastleReign.Policy.values()) {
                        if (policy.key.equals(request.option())) {
                            setPolicy(source, policy);
                            return;
                        }
                    }
                }
                case "color" -> {
                    DyeColor color = DyeColor.byName(request.option(), null);
                    if (color != null) {
                        setColor(source, color);
                        return;
                    }
                }
                case "deposit", "withdraw" -> {
                    if (request.amount() >= 1 && request.amount() <= MAX_TRANSFER) {
                        transfer(source, request.amount(), request.action().equals("deposit"));
                        return;
                    }
                }
                default -> { }
            }
            throw error("invalid_action");
        } catch (CommandSyntaxException failure) {
            CastleManagement.send(player, court, false, ComponentUtils.fromMessage(failure.getRawMessage()));
        }
    }

    private static MutableComponent colorName(DyeColor color) {
        return Component.translatable("color.minecraft." + color.getName());
    }

    private static int showColors(CommandSourceStack source) throws CommandSyntaxException {
        CastleReign.Court court = requireCourt(source.getPlayerOrException(), true);
        source.sendSuccess(() -> Component.translatable(KEY + "color_choices", colorName(court.color)), false);
        for (int row = 0; row < DyeColor.values().length; row += 4) {
            MutableComponent choices = Component.empty();
            for (int i = row; i < row + 4; i++) {
                DyeColor color = DyeColor.values()[i];
                choices.append(colorName(color).withStyle(style -> style.withColor(color.getTextColor())
                    .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                        "/castle color " + color.getName())))).append("  ");
            }
            source.sendSuccess(() -> choices, false);
        }
        return 1;
    }

    private static int setColor(CommandSourceStack source, DyeColor color) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CastleReign.Court court = requireCourt(player, true);
        CastleReign reign = CastleReign.get(player.serverLevel());
        int changed = CastleColors.recolor(player.serverLevel(), reign, court, color);
        court.color = color;
        reign.setDirty();
        return updated(source, player, court, Component.translatable(KEY + "color_changed", colorName(color), changed));
    }

    private static int updated(CommandSourceStack source, ServerPlayer player, CastleReign.Court court,
                               Component feedback) {
        source.sendSuccess(() -> feedback, false);
        CastleManagement.send(player, court, false, feedback);
        return 1;
    }

    private static int buyStaff(CommandSourceStack source, Staff staff) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CastleReign.Court court = requireCourt(player, true);
        ServerLevel level = player.serverLevel();
        CastleReign reign = CastleReign.get(level);
        if (court.emeralds < staff.cost) throw error("treasury_short");

        DialogueNpc recruit = staff.type.get().create(level);
        if (recruit == null) throw error("recruit_failed");
        recruit.setPersistenceRequired();
        for (BlockPos feet : BlockPos.withinManhattan(player.blockPosition(), 3, 1, 3)) {
            if (!level.hasChunkAt(feet) || reign.courtAt(feet) != court) continue;
            BlockPos floor = feet.below();
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                || !level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.above()).isEmpty()
                || !level.getWorldBorder().isWithinBounds(feet)) continue;

            Vec3 position = Vec3.atBottomCenterOf(feet);
            recruit.moveTo(position.x, position.y, position.z, player.getYRot(), 0);
            if (!level.noCollision(recruit) || !level.getEntities(recruit, recruit.getBoundingBox()).isEmpty()) {
                continue;
            }
            if (!level.addFreshEntity(recruit)) throw error("recruit_failed");
            court.emeralds -= staff.cost;
            reign.setDirty();
            return updated(source, player, court,
                Component.translatable(KEY + "recruited", recruit.getType().getDescription()));
        }
        throw error("recruit_space");
    }

    private static int setPolicy(CommandSourceStack source, CastleReign.Policy policy) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CastleReign.Court court = requireCourt(player, true);
        court.policy = policy;
        CastleReign.get(player.serverLevel()).setDirty();
        return updated(source, player, court,
            Component.translatable(KEY + "security_changed", Component.translatable(KEY + "policy." + policy.key)));
    }

    private static int transfer(CommandSourceStack source, int amount, boolean deposit) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CastleReign.Court court = requireCourt(player, true);
        Inventory inventory = player.getInventory();
        int movedAmount = amount;
        if (deposit) {
            if (court.emeralds > Integer.MAX_VALUE - amount) throw error("full");
            if (inventory.countItem(Items.EMERALD) < amount) throw error("inventory_short");
            int remaining = amount;
            for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
                if (inventory.getItem(slot).is(Items.EMERALD)) {
                    remaining -= inventory.removeItem(slot, remaining).getCount();
                }
            }
            court.emeralds += amount;
        } else {
            if (court.emeralds < amount) throw error("treasury_short");
            ItemStack emeralds = new ItemStack(Items.EMERALD, amount);
            // Insert into explicit slots so creative mode cannot consume an overflow stack.
            for (int slot = 0; slot < Inventory.INVENTORY_SIZE && !emeralds.isEmpty(); slot++) {
                ItemStack current = inventory.getItem(slot);
                if (current.isEmpty()) {
                    inventory.setItem(slot, emeralds.split(emeralds.getCount()));
                } else if (ItemStack.isSameItemSameComponents(current, emeralds)) {
                    int moved = Math.min(emeralds.getCount(), current.getMaxStackSize() - current.getCount());
                    if (moved > 0) {
                        current.grow(moved);
                        emeralds.shrink(moved);
                    }
                }
            }
            int withdrawn = amount - emeralds.getCount();
            if (withdrawn == 0) throw error("inventory_full");
            court.emeralds -= withdrawn;
            movedAmount = withdrawn;
        }
        inventory.setChanged();
        CastleReign.get(player.serverLevel()).setDirty();
        return updated(source, player, court, Component.translatable(KEY + (deposit ? "deposited" : "withdrawn"),
            movedAmount));
    }

    private static CastleReign.Court requireCourt(ServerPlayer player, boolean rulerOnly)
        throws CommandSyntaxException {
        CastleReign.Court court = CastleReign.get(player.serverLevel()).courtAt(player.blockPosition());
        if (court == null) throw error("no_court");
        if (rulerOnly && (!court.ruler.equals(player.getUUID()) || player.isSpectator())) throw error("ruler_only");
        return court;
    }

    private static CommandSyntaxException error(String key) {
        return new SimpleCommandExceptionType(Component.translatable(KEY + key)).create();
    }
}
