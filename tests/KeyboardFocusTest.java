import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;

import org.junit.jupiter.api.Test;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.nosam08.enchantmaxxing.ui.*;

/** Keyboard focus in {@link BaseUIScreen}: Tab, arrow keys, and scrolling the focused component into view. */
class KeyboardFocusTest {

    /** A 20x20 focusable box that needs no font or textures. */
    private static class Box extends UIComponent {
        boolean enabled = true;
        int presses = 0;

        Box() {
            super(Sizing.fixed(20), Sizing.fixed(20));
        }

        @Override
        public boolean canFocus() {
            return this.enabled;
        }

        @Override
        public boolean onKeyPress(KeyEvent event) {
            if (!event.isSelection()) return false;
            this.presses++;
            return true;
        }

        @Override
        public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {}
    }

    private static class TestScreen extends BaseUIScreen<FlowLayout> {
        private final Consumer<FlowLayout> contents;

        TestScreen(Consumer<FlowLayout> contents) {
            super(null, null, Component.empty());
            this.contents = contents;
            this.width = 200;
            this.height = 100;
            this.init();
        }

        @Override
        protected FlowLayout createRoot() {
            return UIContainers.verticalFlow(Sizing.fill(), Sizing.fill());
        }

        @Override
        protected void build(FlowLayout root) {
            this.contents.accept(root);
        }

        boolean press(int key) {
            return this.keyPressed(new KeyEvent(key, 0, 0, false));
        }

        void shiftTab() {
            this.keyPressed(new KeyEvent(InputConstants.KEY_TAB, 0, InputConstants.MOD_SHIFT, false));
        }
    }

    private static final int TAB = InputConstants.KEY_TAB;

    private static FlowLayout row(UIComponent... children) {
        var row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
        for (var child : children) row.child(child);
        return row;
    }

    @Test
    void tabCyclesBothWaysAndWraps() {
        Box a = new Box(), b = new Box(), c = new Box();
        var screen = new TestScreen(root -> root.child(a).child(b).child(c));
        screen.press(TAB);
        assertTrue(a.isFocused());
        screen.press(TAB);
        assertTrue(b.isFocused());
        assertFalse(a.isFocused());
        screen.shiftTab();
        screen.shiftTab();
        assertTrue(c.isFocused());
        screen.press(TAB);
        assertTrue(a.isFocused());
    }

    @Test
    void enterGoesToTheFocusedComponentOnly() {
        Box a = new Box(), b = new Box();
        var screen = new TestScreen(root -> root.child(a).child(b));
        screen.press(TAB);
        assertTrue(screen.press(InputConstants.KEY_RETURN));
        assertEquals(1, a.presses);
        assertEquals(0, b.presses);
    }

    @Test
    void tabSkipsDisabledAndCollapsedComponents() {
        Box a = new Box(), disabled = new Box(), collapsed = new Box(), d = new Box();
        disabled.enabled = false;
        var hiddenRow = UIContainers.horizontalFlow(Sizing.fixed(0), Sizing.content()).child(collapsed);
        var screen = new TestScreen(root -> root.child(a).child(disabled).child(hiddenRow).child(d));
        screen.press(TAB);
        screen.press(TAB);
        assertTrue(d.isFocused());
    }

    @Test
    void arrowsMoveToTheNearestComponentThatWay() {
        Box a = new Box(), b = new Box(), c = new Box(), d = new Box();
        var screen = new TestScreen(root -> root.child(row(a, b)).child(row(c, d)));
        screen.press(InputConstants.KEY_RIGHT);
        assertTrue(a.isFocused());
        screen.press(InputConstants.KEY_RIGHT);
        assertTrue(b.isFocused());
        screen.press(InputConstants.KEY_DOWN);
        assertTrue(d.isFocused());
        screen.press(InputConstants.KEY_LEFT);
        assertTrue(c.isFocused());
        screen.press(InputConstants.KEY_UP);
        assertTrue(a.isFocused());
    }

    /** In level mode, pressing an enchantment disables its button; arrows must carry on from there. */
    @Test
    void arrowsContinueFromAComponentThatJustGotDisabled() {
        Box a = new Box(), b = new Box(), c = new Box();
        var screen = new TestScreen(root -> root.child(a).child(b).child(c));
        screen.press(TAB);
        screen.press(TAB);
        b.enabled = false;
        screen.press(InputConstants.KEY_DOWN);
        assertTrue(c.isFocused());
    }

    @Test
    void removedComponentLosesItsPlace() {
        Box a = new Box(), b = new Box();
        var screen = new TestScreen(root -> root.child(a).child(b));
        screen.press(TAB);
        screen.press(TAB);
        b.parent().removeChild(b);
        screen.press(InputConstants.KEY_RETURN);
        assertEquals(0, b.presses);
        screen.press(TAB);
        assertTrue(a.isFocused());
    }

    /** Exposes where the scroll is heading. */
    private static class Scroller extends ScrollContainer<FlowLayout> {
        Scroller(FlowLayout child) {
            super(ScrollDirection.VERTICAL, Sizing.fixed(20), Sizing.fixed(40), child);
        }

        double target() {
            return this.scrollOffset;
        }
    }

    @Test
    void focusScrollsIntoViewEvenBeforeTheLastScrollFinishes() {
        var list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
        for (int i = 0; i < 5; i++) list.child(new Box());
        var scroller = new Scroller(list);
        var screen = new TestScreen(root -> root.child(scroller));
        screen.press(TAB);
        screen.press(TAB);
        assertEquals(0, scroller.target());
        screen.press(TAB);
        assertEquals(20, scroller.target());
        screen.press(TAB);
        assertEquals(40, scroller.target());
        // No frame has been drawn, so the list hasn't moved yet; going back must still undo the scroll.
        screen.shiftTab();
        assertEquals(40, scroller.target());
        screen.shiftTab();
        assertEquals(20, scroller.target());
        screen.shiftTab();
        assertEquals(0, scroller.target());
    }
}
