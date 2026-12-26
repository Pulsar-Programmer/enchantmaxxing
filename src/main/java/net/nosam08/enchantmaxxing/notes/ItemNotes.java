package net.nosam08.enchantmaxxing.notes;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.commands.ItemNoteCommand;
import net.nosam08.enchantmaxxing.profiles.ProfileStore;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/**
 * Personal notes on items, set with {@code /citemnote} and shown in the item's tooltip in the
 * configurable {@link net.nosam08.enchantmaxxing.config.EnchantifyConfig#noteColor note color}.
 *
 * <p>Notes live only on this client. They are kept per world or server, in
 * {@code config/ftt/<sp|mp>/<world>/notes.json} next to the enchant profiles, and are never sent to the
 * server, so nothing about the item changes and other players never see them.
 *
 * <p>A note is keyed the same way enchant tasks are ({@link ItemStackKey}): item type, enchantments,
 * work penalty and custom name. Durability is ignored, so a note survives wear and repair by mending.
 * Two items that match on all of those share a note. When the item changes at an anvil, enchanting table
 * or grindstone the note is moved to the new item, the same way active tasks follow it.
 */
public final class ItemNotes {

    /** Longest note {@code /citemnote set} accepts. */
    public static final int MAX_LENGTH = 256;

    /** Longest tooltip line, in characters, before a note wraps onto the next line. */
    public static final int WRAP_WIDTH = 40;

    /** Typed inside a note to start a new tooltip line. */
    public static final String LINE_BREAK = "\\n";

    private static final String FILE_NAME = "notes.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static final Map<ItemStackKey, String> NOTES = new HashMap<>();

    private ItemNotes() {
    }

    /** Hooks notes into the game: the command, the tooltip and loading per world. Call once from the
     * client initializer, after {@link ProfileStore} has registered its join listener, so this world's
     * folder is known by the time notes load. */
    public static void init() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, _buildContext) -> ItemNoteCommand.register(dispatcher));

        // A listener of its own, so the note still shows on items that have no enchant task.
        ItemTooltipCallback.EVENT.register((stack, _context, _type, lines) -> add_tooltip(stack, lines));

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> load());
        // Every change is saved as it happens, so leaving only has to forget this world's notes.
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> NOTES.clear());
    }

    /** The note on {@code stack}, or null when it has none. */
    public static String get(ItemStack stack) {
        if (stack == null || stack.isEmpty() || NOTES.isEmpty()) return null;
        return NOTES.get(new ItemStackKey(stack));
    }

    /** Sets the note on {@code stack} and saves. */
    public static void set(ItemStack stack, String note) {
        NOTES.put(new ItemStackKey(stack), note);
        save();
    }

    /** Removes the note on {@code stack}; true when there was one. */
    public static boolean clear(ItemStack stack) {
        if (NOTES.remove(new ItemStackKey(stack)) == null) return false;
        save();
        return true;
    }

    /** Moves the note from {@code before} to {@code after}, when the item changed into a new one (anvil,
     * enchanting table, grindstone). Does nothing when {@code before} has no note. An existing note on
     * {@code after} is kept, so combining two noted items never overwrites the result's own note. */
    public static void move(ItemStack before, ItemStack after) {
        if (NOTES.isEmpty() || before == null || before.isEmpty() || after == null || after.isEmpty()) return;
        var from = new ItemStackKey(before);
        var to = new ItemStackKey(after);
        if (from.equals(to)) return;
        String note = NOTES.get(from);
        if (note == null) return;
        NOTES.remove(from);
        NOTES.putIfAbsent(to, note);
        save();
    }

    /** {@code stack} as it was before the enchanting table enchanted it: the same item and name with no
     * enchantments. Books turn into enchanted books there, so a plain book's note can't be traced. */
    public static ItemStack before_enchanting(ItemStack enchanted) {
        ItemStack before = Enchantips.stripEnchantments(enchanted);
        if (enchanted.has(DataComponents.CUSTOM_NAME)) {
            before.set(DataComponents.CUSTOM_NAME, enchanted.get(DataComponents.CUSTOM_NAME));
        }
        return before;
    }

    /** Adds the note under the item's enchantments and any enchant-task lines. */
    static void add_tooltip(ItemStack stack, List<Component> lines) {
        String note = get(stack);
        if (note == null) return;

        int color = EnchantifyClient.CONFIG.noteColor.getRGB() & 0xFFFFFF;
        int index = Enchantips.enchantment_line_idx(stack);
        var task = Enchantips.ACTIVE_TASKS.get(new ItemStackKey(stack));
        if (task != null) index += task.profile.size();
        index = Math.max(0, Math.min(index, lines.size()));

        for (String line : wrap(note, WRAP_WIDTH)) {
            lines.add(index++, Component.literal(line).withColor(color));
        }
    }

    /** Splits a note into tooltip lines: at each typed {@code \n}, then by words so no line runs past
     * {@code width} characters. A single word longer than {@code width} is cut. */
    public static List<String> wrap(String note, int width) {
        List<String> out = new ArrayList<>();
        for (String paragraph : note.split(java.util.regex.Pattern.quote(LINE_BREAK), -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.trim().split("\\s+")) {
                if (word.isEmpty()) continue;
                while (word.length() > width) {
                    if (line.length() > 0) { out.add(line.toString()); line.setLength(0); }
                    out.add(word.substring(0, width));
                    word = word.substring(width);
                }
                if (line.length() > 0 && line.length() + 1 + word.length() > width) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            out.add(line.toString());
        }
        // Drop blank lines at the ends (from a leading or trailing \n), keep ones in between.
        while (!out.isEmpty() && out.get(out.size() - 1).isEmpty()) out.remove(out.size() - 1);
        while (!out.isEmpty() && out.get(0).isEmpty()) out.remove(0);
        return out;
    }

    /** Writes this world's notes to disk off the client thread. No-op when not in a world. */
    static void save() {
        Path dir = ProfileStore.world_directory();
        HolderLookup.Provider lookup = ProfileStore.registry_lookup();
        if (dir == null || lookup == null) return;

        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
        JsonArray notes = new JsonArray();
        for (Map.Entry<ItemStackKey, String> entry : NOTES.entrySet()) {
            ItemStack stack = entry.getKey().inner();
            if (stack == null || stack.isEmpty()) continue;
            JsonObject note = new JsonObject();
            note.add("item", ItemStack.CODEC.encodeStart(ops, stack).getOrThrow());
            note.addProperty("note", entry.getValue());
            notes.add(note);
        }
        JsonObject root = new JsonObject();
        root.add("notes", notes);
        ProfileStore.write_async(dir, FILE_NAME, GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
    }

    /** Replaces the notes in memory with this world's saved notes. */
    static void load() {
        NOTES.clear();
        Path dir = ProfileStore.world_directory();
        HolderLookup.Provider lookup = ProfileStore.registry_lookup();
        if (dir == null || lookup == null) return;

        Path file = dir.resolve(FILE_NAME);
        if (!Files.exists(file)) return;

        RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, lookup);
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            JsonArray notes = root.getAsJsonArray("notes");
            if (notes == null) return;
            for (JsonElement element : notes) {
                try {
                    JsonObject note = element.getAsJsonObject();
                    ItemStack stack = ItemStack.CODEC.parse(ops, note.get("item")).getOrThrow();
                    String text = note.get("note").getAsString();
                    if (!text.isBlank()) NOTES.put(new ItemStackKey(stack), text);
                } catch (Exception e) {
                    // One unreadable entry (e.g. an item from a mod that was removed) shouldn't lose the rest.
                    EnchantifyClient.LOGGER.warn("Skipping an item note that could not be read", e);
                }
            }
        } catch (Exception e) {
            EnchantifyClient.LOGGER.error("Failed to load item notes", e);
        }
    }
}
