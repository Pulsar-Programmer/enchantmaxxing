package net.nosam08.enchantmaxxing.notes;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.labs.LabsConfig;

/**
 * {@code /citemnote} — attach a personal text note to the item in your main hand.
 *
 * <ul>
 *     <li>{@code /citemnote} — show the note on the held item (or say it has none).</li>
 *     <li>{@code /citemnote set <text>} — set the note; {@code \n} in the text means a line break.</li>
 *     <li>{@code /citemnote clear} — remove the note.</li>
 * </ul>
 *
 * The note is kept client-side only, stored per world/server by {@link ItemNotes}. It is never sent to
 * the server and does not change the item, so other players never see it.
 */
public final class ItemNoteCommand {

    private ItemNoteCommand() {}

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("citemnote")
            .executes(ItemNoteCommand::show_note)
            .then(ClientCommands.literal("set")
                .then(ClientCommands.argument("text", StringArgumentType.greedyString())
                    .executes(ItemNoteCommand::set_note)))
            .then(ClientCommands.literal("clear")
                .executes(ItemNoteCommand::clear_note)));
    }

    /** The main-hand stack, or null after reporting why there is none to work with. */
    private static ItemStack held_stack(FabricClientCommandSource source) {
        // Keep the command registered client-side even when disabled so note text stays local.
        if (!LabsConfig.item_notes) return null;
        LocalPlayer player = source.getPlayer();
        if (player == null) return null;
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            source.sendError(Component.translatable("command.enchantify.itemnote.empty_hand"));
            return null;
        }
        return stack;
    }

    private static int show_note(CommandContext<FabricClientCommandSource> ctx) {
        FabricClientCommandSource source = ctx.getSource();
        ItemStack stack = held_stack(source);
        if (stack == null) return 0;
        String note = ItemNotes.get(stack);
        if (note == null) {
            source.sendFeedback(Component.translatable("command.enchantify.itemnote.none", stack.getHoverName()));
        } else {
            source.sendFeedback(Component.translatable("command.enchantify.itemnote.show",
                stack.getHoverName(), Component.literal(note)));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int set_note(CommandContext<FabricClientCommandSource> ctx) {
        FabricClientCommandSource source = ctx.getSource();
        ItemStack stack = held_stack(source);
        if (stack == null) return 0;
        String note = StringArgumentType.getString(ctx, "text").trim();
        if (note.isEmpty()) {
            source.sendError(Component.translatable("command.enchantify.itemnote.empty_note"));
            return 0;
        }
        if (note.length() > ItemNotes.MAX_LENGTH) {
            source.sendError(Component.translatable("command.enchantify.itemnote.too_long", ItemNotes.MAX_LENGTH));
            return 0;
        }
        ItemNotes.set(stack, note);
        source.sendFeedback(Component.translatable("command.enchantify.itemnote.set", stack.getHoverName()));
        return Command.SINGLE_SUCCESS;
    }

    private static int clear_note(CommandContext<FabricClientCommandSource> ctx) {
        FabricClientCommandSource source = ctx.getSource();
        ItemStack stack = held_stack(source);
        if (stack == null) return 0;
        if (!ItemNotes.clear(stack)) {
            source.sendFeedback(Component.translatable("command.enchantify.itemnote.none", stack.getHoverName()));
            return 0;
        }
        source.sendFeedback(Component.translatable("command.enchantify.itemnote.cleared", stack.getHoverName()));
        return Command.SINGLE_SUCCESS;
    }
}
