package net.nosam08.enchantmaxxing.checklist;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.nosam08.enchantmaxxing.EnchantifyClient;
import net.nosam08.enchantmaxxing.checklist.ChecklistPlan.Source;

/**
 * Ticks the Enchantment Checklist (issue #106) off automatically: while a container screen is open
 * it looks at the enchanted books in the container's own slots (chests, barrels, shulker boxes, the
 * ender chest, anvil and grindstone inputs) or, on a trading screen, at what the villager sells, and
 * hands them to {@link Checklist#saw}. The player's own inventory is read live by the checklist itself.
 */
public final class ChecklistDetector {

    private ChecklistDetector() {}

    /** Ticks between scans of an open screen. */
    private static final int SCAN_INTERVAL = 10;

    /** Hooks every container screen as it opens. Call once from client init. */
    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof AbstractContainerScreen<?> container)) return;
            // The player's own inventory is read live, and the creative tabs list every book there is.
            if (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen) return;

            // Fabric resets a screen's own events on every (re)init, so this registers once per init.
            Scanner scanner = new Scanner(container);
            ScreenEvents.afterTick(screen).register(_screen -> scanner.tick());
        });
    }

    /** Per-screen scan state. */
    private static final class Scanner {
        private final AbstractContainerScreen<?> screen;
        private int ticks = 0;
        /** Signature of the books seen at the last scan; null before the first one. */
        private Integer last = null;
        /** Set after an unexpected error so a broken screen does not flood the log. */
        private boolean failed = false;

        Scanner(AbstractContainerScreen<?> screen) {
            this.screen = screen;
        }

        void tick() {
            if (failed) return;
            // Scan on the first tick, then every SCAN_INTERVAL ticks.
            if (ticks++ % SCAN_INTERVAL != 0) return;
            try {
                scan();
            } catch (RuntimeException e) {
                failed = true;
                EnchantifyClient.LOGGER.warn("Enchantment checklist scan failed on {}; skipping this screen",
                    screen.getClass().getSimpleName(), e);
            }
        }

        private void scan() {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null) return;

            Source source;
            List<ItemStack> books = new ArrayList<>();

            if (screen instanceof MerchantScreen merchant) {
                // Offers arrive by packet after the screen opens, hence the repeated scans.
                source = Source.VILLAGER;
                var offers = merchant.getMenu().getOffers();
                if (offers == null) return;
                for (MerchantOffer offer : offers) {
                    if (offer == null) continue;
                    add_if_book(offer.getResult(), books);
                }
            } else {
                source = Source.STORAGE;
                var menu = screen.getMenu();
                if (menu == null) return;
                for (Slot slot : menu.slots) {
                    if (slot == null || slot.container instanceof Inventory) continue;
                    add_if_book(slot.getItem(), books);
                }
            }

            int signature = signature(books);
            if (last != null && last == signature) return;
            last = signature;

            if (!books.isEmpty()) Checklist.saw(books, source);
        }

        /** Only enchanted books can tick the checklist, so everything else is left out of the scan. */
        private static void add_if_book(ItemStack stack, List<ItemStack> into) {
            if (stack != null && !stack.isEmpty() && stack.getItem() == Items.ENCHANTED_BOOK) {
                into.add(stack);
            }
        }

        /** Cheap hash of the books' components and counts, in slot order. */
        private static int signature(List<ItemStack> books) {
            int h = 1;
            for (ItemStack stack : books) {
                h = 31 * h + Objects.hash(stack.getComponents(), stack.getCount());
            }
            return h;
        }
    }
}
