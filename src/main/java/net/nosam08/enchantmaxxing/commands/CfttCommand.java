package net.nosam08.enchantmaxxing.commands;

import java.util.Optional;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;

/**
 * {@code /cftt <enchantment> [level]}: a creative-mode shortcut that puts an enchantment straight onto the
 * item in your main hand, e.g. {@code /cftt mending 1} or {@code /cftt minecraft:sharpness}.
 *
 * <ul>
 *   <li>Leaving out the level applies the enchantment's highest level.</li>
 *   <li>A level replaces whatever level of that enchantment the item already has, so it can also lower one.</li>
 *   <li>Level {@code 0} removes the enchantment.</li>
 *   <li>A plain book turns into an enchanted book.</li>
 * </ul>
 *
 * It ignores which enchantments are normally allowed together or on that item, the same freedom creative mode
 * gives everywhere else. It is a client command, so it works on any world or server where you are in creative
 * mode: the changed item is sent to the server through the creative inventory, exactly as if you had placed it
 * in your hotbar from the creative menu.
 */
public final class CfttCommand {

    /** Highest level an item's enchantment component stores. */
    public static final int MAX_LEVEL = 255;

    /** First hotbar slot in the player's inventory menu, which is how the creative slot packet numbers slots. */
    private static final int HOTBAR_MENU_SLOT_START = 36;

    private CfttCommand() {
    }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("cftt")
            .then(ClientCommands.argument("enchantment", IdentifierArgument.id())
                // Enchantments come from the server's registries, so suggest from the live connection.
                .suggests((context, builder) -> {
                    Registry<Enchantment> enchantments = enchantments();
                    return enchantments == null
                        ? builder.buildFuture()
                        : SuggestionContext.suggestResource(enchantments.keySet(), builder);
                })
                .executes(context -> run(context, -1))
                .then(ClientCommands.argument("level", IntegerArgumentType.integer(0, MAX_LEVEL))
                    .executes(context -> run(context, IntegerArgumentType.getInteger(context, "level"))))));
    }

    /** Runs the command. {@code requested_level} is -1 when no level was typed, meaning "max it". */
    private static int run(CommandContext<FabricClientCommandSource> context, int requested_level) {
        FabricClientCommandSource source = context.getSource();
        Minecraft client = source.getClient();
        var player = source.getPlayer();

        if (player == null || client.gameMode == null) {
            return 0;
        }

        if (!player.hasInfiniteMaterials()) {
            source.sendError(Component.translatable("command.enchantify.cftt.not_creative"));
            return 0;
        }

        Identifier id = context.getArgument("enchantment", Identifier.class);
        Registry<Enchantment> enchantments = enchantments();
        Optional<Holder.Reference<Enchantment>> found = enchantments == null ? Optional.empty() : enchantments.get(id);
        if (found.isEmpty()) {
            source.sendError(Component.translatable("command.enchantify.cftt.unknown", id.toString()));
            return 0;
        }
        Holder<Enchantment> enchantment = found.get();

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            source.sendError(Component.translatable("command.enchantify.cftt.empty_hand"));
            return 0;
        }

        int level = requested_level < 0 ? enchantment.value().getMaxLevel() : requested_level;
        ItemStack result = apply(held, enchantment, level);

        // Update the hand locally, then send the stack through the creative inventory so the server keeps it.
        player.setItemInHand(InteractionHand.MAIN_HAND, result);
        client.gameMode.handleCreativeModeItemAdd(result, HOTBAR_MENU_SLOT_START + player.getInventory().getSelectedSlot());

        if (level == 0) {
            source.sendFeedback(Component.translatable("command.enchantify.cftt.removed",
                enchantment.value().description(), result.getHoverName()));
        } else {
            source.sendFeedback(Component.translatable("command.enchantify.cftt.applied",
                Enchantment.getFullname(enchantment, level), result.getHoverName()));
        }
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Returns a copy of {@code stack} with {@code enchantment} set to exactly {@code level} (0 removes it).
     * Books keep their enchantments in the stored-enchantments component, which
     * {@link EnchantmentHelper#updateEnchantments} picks for us; a plain book becomes an enchanted book first.
     */
    public static ItemStack apply(ItemStack stack, Holder<Enchantment> enchantment, int level) {
        ItemStack result = stack.getItem() == Items.BOOK && level > 0
            ? new ItemStack(Items.ENCHANTED_BOOK, stack.getCount())
            : stack.copy();
        EnchantmentHelper.updateEnchantments(result, enchants -> enchants.set(enchantment, level));
        return result;
    }

    /** The connection's enchantment registry, or null when there is none (e.g. not in a world). */
    private static Registry<Enchantment> enchantments() {
        try {
            return EnchantmaxBuilder.all_enchantments();
        } catch (Exception e) {
            return null;
        }
    }
}
