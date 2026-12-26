package net.nosam08.enchantmaxxing.notes;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/**
 * Starts the item notes feature: the {@code /citemnote} command, the note in item tooltips, and loading
 * and saving notes per world. It has its own client entrypoint in fabric.mod.json, so it runs on its own
 * beside the rest of FTT.
 */
public class ItemNotesClient implements ClientModInitializer {

    public static final Logger LOGGER = LoggerFactory.getLogger("enchantify/itemnotes");

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, _buildContext) -> ItemNoteCommand.register(dispatcher));
        ItemTooltipCallback.EVENT.register((stack, _context, _type, lines) -> ItemNotes.add_tooltip(stack, lines));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> NoteStore.on_join(client));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NoteStore.on_disconnect());
    }
}
