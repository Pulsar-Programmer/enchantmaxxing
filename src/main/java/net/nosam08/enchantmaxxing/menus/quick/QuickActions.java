package net.nosam08.enchantmaxxing.menus.quick;

import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonObject;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.aom.actors.AnvilOrdering;
import net.nosam08.enchantmaxxing.aom.graph.TaskGraphMenu;
import net.nosam08.enchantmaxxing.emm.EnchantmaxBuilder;
import net.nosam08.enchantmaxxing.emm.EnchantmaxMenu;
import net.nosam08.enchantmaxxing.menus.api.FttMenus;
import net.nosam08.enchantmaxxing.menus.api.MenuAction;
import net.nosam08.enchantmaxxing.menus.api.MenuActionContext;
import net.nosam08.enchantmaxxing.menus.api.MenuActionType;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkin;
import net.nosam08.enchantmaxxing.menus.skin.MenuSkins;
import net.nosam08.enchantmaxxing.profiles.DefaultProfiles;
import net.nosam08.enchantmaxxing.profiles.Profiles;
import net.nosam08.enchantmaxxing.tooltips.Enchantips;
import net.nosam08.enchantmaxxing.tooltips.ds.EnchantmaxProfile;
import net.nosam08.enchantmaxxing.tooltips.ds.ItemStackKey;

/** The action types every menu file can use. The list, with examples, is in {@code docs/custom-menus.md}. */
public final class QuickActions {
    private QuickActions() {}

    /** A button's action, or why it can't have one. */
    public record Resolved(@Nullable MenuAction action, @Nullable String problem) {}

    /** Works out what a button from a menu file does. Never throws: mistakes become the problem text. */
    public static Resolved resolve(QuickMenuDef.ButtonDef button, QuickMenuDef.Source source) {
        if (button.problem() != null) return new Resolved(null, button.problem());
        MenuActionType type = FttMenus.action(button.action());
        if (type == null) {
            return new Resolved(null, "unknown action \"" + button.action() + "\" (is the mod that adds it installed?)");
        }
        try {
            return new Resolved(type.create(button.params(), source), null);
        } catch (RuntimeException e) {
            return new Resolved(null, e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    public static void registerBuiltIns() {
        FttMenus.registerAction("ftt:none", (params, source) -> ctx -> {});

        FttMenus.registerAction("ftt:close", (params, source) -> MenuActionContext::close);

        FttMenus.registerAction("ftt:maxing", (params, source) -> QuickActions::openMaxing);

        FttMenus.registerAction("ftt:anvil_order", (params, source) -> ctx -> EnchantifyClient.on_amenu_open(ctx.client()));

        FttMenus.registerAction("ftt:graph", (params, source) -> QuickActions::openGraph);

        FttMenus.registerAction("ftt:hub", (params, source) -> ctx -> ctx.open(new MenuHubScreen(ctx.item())));

        FttMenus.registerAction("ftt:menu", (params, source) -> {
            String id = requireString(params, "menu");
            return ctx -> {
                QuickMenuDef menu = QuickMenus.get(id);
                if (menu == null) {
                    ctx.notify(Component.translatable("ftt.menus.no_such_menu", id));
                    return;
                }
                ctx.open(new QuickMenuScreen(menu, ctx.item(), ctx.screen()));
            };
        });

        FttMenus.registerAction("ftt:profile", (params, source) -> {
            String name = requireString(params, "profile");
            return ctx -> applyProfile(ctx, name);
        });

        FttMenus.registerAction("ftt:skin", (params, source) -> {
            String skin = params.has("skin") ? params.get("skin").getAsString() : "next";
            return ctx -> {
                MenuSkin picked = switch (skin) {
                    case "next" -> MenuSkins.cycle(1);
                    case "previous" -> MenuSkins.cycle(-1);
                    default -> {
                        MenuSkins.choose(skin);
                        yield MenuSkins.current();
                    }
                };
                ctx.notify(Component.translatable("ftt.menus.skin_now", picked.name()));
            };
        });

        FttMenus.registerAction("ftt:command", (params, source) -> {
            // Servers can send resource packs, so only menus the player wrote may speak for them.
            if (source != QuickMenuDef.Source.PLAYER) {
                throw new IllegalArgumentException("commands only run from your own menus in config/ftt/menus");
            }
            String command = requireString(params, "command").trim();
            String withoutSlash = command.startsWith("/") ? command.substring(1) : command;
            if (withoutSlash.isEmpty()) throw new IllegalArgumentException("\"command\" is empty");
            boolean keepOpen = params.has("keep_open") && params.get("keep_open").getAsBoolean();
            return ctx -> {
                if (ctx.client().player == null) return;
                if (!keepOpen) ctx.close();
                ctx.client().player.connection.sendCommand(withoutSlash);
            };
        });
    }

    private static String requireString(JsonObject params, String key) {
        if (!params.has(key) || !params.get(key).isJsonPrimitive() || params.get(key).getAsString().isBlank()) {
            throw new IllegalArgumentException("this action needs \"" + key + "\"");
        }
        return params.get(key).getAsString();
    }

    private static boolean needsItem(MenuActionContext ctx) {
        if (ctx.item().isEmpty()) {
            ctx.notify(Component.translatable("ftt.menus.need_item"));
            return true;
        }
        return false;
    }

    /** Opens the maxing menu on the menu's item. Unlike the X key it always shows the menu, even with "Max Out Items by Default" on. */
    private static void openMaxing(MenuActionContext ctx) {
        if (needsItem(ctx)) return;
        var instructions = EnchantmaxBuilder.build_direct(ctx.item());
        if (instructions.isEmpty()) {
            ctx.notify(Component.translatable("ftt.menus.nothing_to_max"));
            return;
        }
        ctx.open(EnchantmaxMenu.direct(ctx.item(), instructions));
    }

    /** Opens the order graph for the menu's item, the same as the graph key. */
    private static void openGraph(MenuActionContext ctx) {
        if (needsItem(ctx)) return;
        var key = new ItemStackKey(ctx.item());
        var profile = Enchantips.ACTIVE_TASKS.get(key);
        if (profile == null) {
            ctx.notify(Component.translatable("ftt.menus.no_task"));
            return;
        }
        var order = AnvilOrdering.request(key, profile);
        if (order == null) {
            ctx.notify(Component.translatable("message.enchantify.calculating_order"));
            return;
        }
        ctx.open(new TaskGraphMenu(order.object, order));
    }

    /** Starts a saved profile (or "default") on the menu's item, like picking it in the maxing menu and pressing Apply. */
    private static void applyProfile(MenuActionContext ctx, String name) {
        if (needsItem(ctx)) return;
        ItemStack item = ctx.item();
        EnchantmaxProfile profile;
        if (name.equalsIgnoreCase("default")) {
            profile = DefaultProfiles.profile_for(item);
        } else if (!Profiles.list().contains(Profiles.sanitize(name))) {
            ctx.notify(Component.translatable("ftt.menus.no_such_profile", name));
            return;
        } else {
            profile = fromSaved(item, name);
        }
        if (profile == null) {
            ctx.notify(Component.translatable("ftt.menus.profile_nothing_left", name));
            return;
        }
        if (ctx.client().player != null) {
            ctx.client().player.playSound(EnchantifyClient.CONFIG.anvil_apply_sound ? SoundEvents.ANVIL_USE : SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 1.0F);
        }
        Enchantips.start_tooltips(item, profile);
        ctx.close();
    }

    /** A saved profile's goals the item still needs, the same way the Default profile is resolved. */
    @Nullable
    private static EnchantmaxProfile fromSaved(ItemStack item, String name) {
        var registry = EnchantmaxBuilder.all_enchantments();
        var existing = EnchantmaxBuilder.levels_map(item);
        EnchantmaxProfile profile = new EnchantmaxProfile();
        for (Profiles.Entry entry : Profiles.load(name)) {
            Identifier id = Identifier.tryParse(entry.id());
            if (id == null) continue;
            if (existing.getOrDefault(id, 0) >= entry.level()) continue;
            Optional<Holder.Reference<Enchantment>> ref = registry.get(id);
            ref.ifPresent(r -> profile.profile.add(new EnchantmentInstance(r, entry.level())));
        }
        return profile.profile.isEmpty() ? null : profile;
    }
}
