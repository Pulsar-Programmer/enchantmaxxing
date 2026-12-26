import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.nosam08.enchantmaxxing.info.EnchantmentSprites;
import net.nosam08.enchantmaxxing.info.IconSet;
import net.nosam08.enchantmaxxing.info.SearchFocus;
import net.nosam08.enchantmaxxing.info.viewers.RecipeViewers;
import net.nosam08.enchantmaxxing.labs.LabsConfig;
import net.nosam08.enchantmaxxing.ui.*;

/** The Enchantment Viewer's icons and its smaller scale. */
class EnchantmentViewerTest {

    private static String sprite(String id, IconSet set, int candidate) {
        return EnchantmentSprites.candidates(id, set).get(candidate).toString();
    }

    @Test
    void resourcePackIconsWinOverThePickedSet() {
        assertEquals("enchantify:enchantment/minecraft/sharpness", sprite("minecraft:sharpness", IconSet.ICON_SET_1, 0));
        assertEquals("enchantify:enchantment_set_1/minecraft/sharpness", sprite("minecraft:sharpness", IconSet.ICON_SET_1, 1));
        assertEquals("enchantify:enchantment_set_2/minecraft/sharpness", sprite("minecraft:sharpness", IconSet.ICON_SET_2, 1));
    }

    @Test
    void allSetsCoverTheSameEnchantments() throws Exception {
        var one = icons("enchantment_set_1");
        assertEquals(43, one.size());
        assertEquals(one, icons("enchantment_set_2"));
        assertEquals(one, icons("enchantment_set_4"));
        assertEquals(IconSet.ICON_SET_1, LabsConfig.icon_set);
    }

    private static TreeSet<String> icons(String folder) throws Exception {
        var root = Path.of(System.getProperty("ftt.resourcesDir"), "assets/enchantify/textures/gui/sprites", folder);
        var names = new TreeSet<String>();
        try (var files = Files.walk(root)) {
            files.filter(Files::isRegularFile).forEach(f -> names.add(root.relativize(f).toString()));
        }
        return names;
    }

    @Test
    void theViewerFollowsTheGuiScaleInWholePixels() {
        int[] regular = {1, 2, 3, 3, 4, 5, 6, 6};
        int[] condensed = {1, 2, 2, 2, 3, 3, 4, 4};
        for (int scale = 1; scale <= 8; scale++) {
            assertEquals(regular[scale - 1], ScaledContainer.shrink(scale, 0.75));
            assertEquals(condensed[scale - 1], ScaledContainer.shrink(scale, 0.5));
        }
    }

    @Test
    void labsHasASectionPerFeature() {
        var sections = LabsConfig.category().groups().stream().map(group -> group.getName()).toList();
        assertEquals(java.util.List.of("Enchantmaxxing Menu", "Anvil Ordering", "Checklist", "Enchantment Viewer", "Item Notes"), sections);
        assertFalse(LabsConfig.condensed);
        assertFalse(LabsConfig.item_notes);
    }

    /** At half scale a 100x100 screen has room for 200x200, and the mouse lands where things are drawn. */
    @Test
    void halfScaleDoublesTheRoomAndMapsTheMouse() {
        var clicked = new double[2];
        var box = new UIComponent(Sizing.fixed(20), Sizing.fixed(20)) {
            @Override
            public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {}
        };
        box.mouseDown().subscribe((click, doubled) -> {
            clicked[0] = click.x();
            clicked[1] = click.y();
            return true;
        });
        box.margins(Insets.of(100, 0, 100, 0));
        var inner = UIContainers.verticalFlow(Sizing.fill(), Sizing.fill()).child(box);
        var root = new ScaledContainer<>(inner, () -> 0.5);
        root.inflate(Size.of(100, 100));
        root.moveTo(0, 0);

        assertEquals(200, inner.width());
        assertSame(box, root.childAt(55, 55));
        assertNotSame(box, root.childAt(45, 45));
        root.updateHover(55, 55, true);
        assertTrue(box.hovered());
        assertTrue(root.onMouseDown(new MouseButtonEvent(55, 56, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false));
        assertArrayEquals(new double[] {110, 112}, clicked);
    }

    /** The hooks into JEI, REI and EMI must stay out of the way of players who have none of them. */
    @Test
    void theKeyWorksWithoutARecipeViewer() {
        Mc.boot();
        assertFalse(RecipeViewers.typing());
        assertTrue(RecipeViewers.hovered(null).isEmpty());
    }

    @Test
    void movingTheMouseAfterSearchingEndsTheTyping() {
        var focus = new SearchFocus();
        focus.tick(true);
        assertTrue(focus.pointing(0, 0), "the box was left focused earlier");
        focus.tick(false);
        focus.tick(true);
        assertFalse(focus.pointing(500, 500), "the box was just clicked");
        focus.typed(500, 500);
        assertFalse(focus.pointing(503, 500), "only a nudge");
        assertTrue(focus.pointing(500, 540));
        focus.typed(500, 540);
        assertFalse(focus.pointing(500, 540), "typing again");
    }
}
