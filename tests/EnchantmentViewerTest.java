import static org.junit.jupiter.api.Assertions.*;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.item.Items;
import net.nosam08.enchantmaxxing.info.EnchantmentSprites;
import net.nosam08.enchantmaxxing.info.IconSet;
import net.nosam08.enchantmaxxing.info.ItemIconLayer;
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
        assertEquals("enchantify:enchantment_set_3/minecraft/sharpness", sprite("minecraft:sharpness", IconSet.ICON_SET_3, 1));
        assertEquals("enchantify:enchantment_set_4/minecraft/sharpness", sprite("minecraft:sharpness", IconSet.ICON_SET_4, 1));
    }

    @Test
    void allSetsCoverTheSameEnchantments() throws Exception {
        var one = icons("enchantment_set_1");
        assertEquals(43, one.size());
        assertEquals(one, icons("enchantment_set_2"));
        assertEquals(one, icons("enchantment_set_4"));
        Mc.boot();
        for (String file : one) {
            String id = file.replace('/', ':').replace(".png", "");
            var layers = ItemIconLayer.forEnchantment(id);
            assertFalse(layers.isEmpty(), id);
            if (!id.equals("minecraft:multishot")) {
                var effect = layers.getFirst().effect();
                assertNotNull(effect, id);
                var path = Path.of(System.getProperty("ftt.resourcesDir"), "assets/enchantify/textures/gui/sprites",
                    effect.getPath() + ".png");
                var image = ImageIO.read(path.toFile());
                assertEquals(16, image.getWidth(), id);
                assertEquals(16, image.getHeight(), id);
                assertTrue(image.getColorModel().hasAlpha(), id);
            }
            for (var layer : layers) {
                assertTrue(layer.size() > 0 && layer.x() >= 0 && layer.y() >= 0
                    && layer.x() + layer.size() <= 16 && layer.y() + layer.size() <= 16, id);
            }
        }
        assertTrue(ItemIconLayer.forEnchantment("mod:sharpness").isEmpty());
        assertEquals(IconSet.ICON_SET_1, LabsConfig.icon_set);
    }

    @Test
    void multishotUsesThreeSeparateVanillaArrows() {
        Mc.boot();
        var arrows = ItemIconLayer.forEnchantment("minecraft:multishot");
        assertEquals(3, arrows.size());
        assertTrue(arrows.stream().allMatch(layer -> layer.stack().is(Items.ARROW)));
        assertEquals(3, arrows.stream().map(ItemIconLayer::x).distinct().count());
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
