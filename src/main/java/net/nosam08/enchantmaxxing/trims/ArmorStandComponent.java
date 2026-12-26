package net.nosam08.enchantmaxxing.trims;

import java.util.function.Function;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** An armor stand with the given gear. Drag it to turn and tilt it, scroll to zoom. */
final class ArmorStandComponent extends UIComponent {

    private static final float DEGREES_PER_PIXEL = 1.5f;
    private static final float MAX_TILT = 80;
    /** Room for the stand in blocks, so it stays inside however it is turned. */
    private static final float WIDE = 1.3f, TALL = 2.4f;

    private static final float ZOOM_STEP = 1.15f, MIN_ZOOM = 0.5f, MAX_ZOOM = 5;

    private final Function<EquipmentSlot, ItemStack> armor;
    private final ArmorStandRenderState stand = new ArmorStandRenderState();
    private float turn = 30;
    private float tilt = 15;
    private float zoom = 1;
    /** How far zooming has moved the stand from the center, in pixels. */
    private float shiftX = 0, shiftY = 0;
    private boolean dragging = false;

    ArmorStandComponent(Function<EquipmentSlot, ItemStack> armor) {
        super(Sizing.fixed(0), Sizing.fixed(0));
        this.armor = armor;
        this.stand.entityType = EntityTypes.ARMOR_STAND;
        this.stand.showBasePlate = true;
        this.stand.showArms = true;
        this.stand.bodyRot = 180; // Facing the player.
        this.cursorStyle(CursorStyle.HAND);
    }

    @Override
    public void draw(GuiGraphicsExtractor context, int mouseX, int mouseY, float partialTicks, float delta) {
        this.stand.headEquipment = this.armor.apply(EquipmentSlot.HEAD);
        this.stand.chestEquipment = this.armor.apply(EquipmentSlot.CHEST);
        this.stand.legsEquipment = this.armor.apply(EquipmentSlot.LEGS);
        this.stand.feetEquipment = this.armor.apply(EquipmentSlot.FEET);
        this.stand.rightHandItemStack = this.armor.apply(EquipmentSlot.MAINHAND);
        this.stand.leftHandItemStack = this.armor.apply(EquipmentSlot.OFFHAND);
        hold(this.stand.rightHandItemState, this.stand.rightHandItemStack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND);
        hold(this.stand.leftHandItemState, this.stand.leftHandItemStack, ItemDisplayContext.THIRD_PERSON_LEFT_HAND);

        var rotation = new Quaternionf().rotationXYZ(
            (float) Math.toRadians(this.tilt), (float) Math.toRadians(this.turn), (float) Math.PI);
        // An entity's origin is at its feet. Turn it around its middle instead, one block up.
        var middle = new Vector3f(0, 1, 0).rotate(rotation).negate();
        float scale = Math.min(this.width / WIDE, this.height / TALL) * this.zoom;
        middle.add(this.shiftX / scale, this.shiftY / scale, 0);
        context.entity(this.stand, scale, middle, rotation, null,
            this.x, this.y, this.x + this.width, this.y + this.height);
    }

    private static void hold(ItemStackRenderState hand, ItemStack tool, ItemDisplayContext context) {
        var client = Minecraft.getInstance();
        client.getItemModelResolver().updateForTopItem(hand, tool, context, client.level, null, 0);
    }

    @Override
    public boolean onMouseDown(MouseButtonEvent click, boolean doubled) {
        this.dragging = click.button() == InputConstants.MOUSE_BUTTON_LEFT;
        return this.dragging;
    }

    @Override
    public boolean onMouseDrag(MouseButtonEvent click, double deltaX, double deltaY) {
        if (!this.dragging) return false;
        this.turn -= (float) deltaX * DEGREES_PER_PIXEL;
        this.tilt = Math.clamp(this.tilt + (float) deltaY * DEGREES_PER_PIXEL, -MAX_TILT, MAX_TILT);
        return true;
    }

    /** Zooms toward the mouse, so what is under it stays there. */
    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        float next = Math.clamp(this.zoom * (float) Math.pow(ZOOM_STEP, amount), MIN_ZOOM, MAX_ZOOM);
        float ratio = next / this.zoom;
        this.zoom = next;
        this.shiftX = shift(this.shiftX, (float) mouseX - this.x - this.width / 2f, ratio, this.width);
        this.shiftY = shift(this.shiftY, (float) mouseY - this.y - this.height / 2f, ratio, this.height);
        return true;
    }

    /** Never further than the zoomed stand sticks out, so it is back in the center at its normal size. */
    private float shift(float shift, float mouse, float ratio, int size) {
        float most = Math.max(0, size * (this.zoom - 1) / 2);
        return Math.clamp(mouse - (mouse - shift) * ratio, -most, most);
    }

    @Override
    public boolean onMouseUp(MouseButtonEvent click) {
        this.dragging = false;
        return false;
    }
}
