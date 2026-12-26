package net.nosam08.enchantmaxxing.trims;

import java.util.function.Function;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.nosam08.enchantmaxxing.ui.CursorStyle;
import net.nosam08.enchantmaxxing.ui.Sizing;
import net.nosam08.enchantmaxxing.ui.UIComponent;

/** An armor stand with the given gear. Drag it to turn and tilt it. */
final class ArmorStandComponent extends UIComponent {

    private static final float DEGREES_PER_PIXEL = 1.5f;
    private static final float MAX_TILT = 80;
    /** Room for the stand in blocks, so it stays inside however it is turned. */
    private static final float WIDE = 1.3f, TALL = 2.4f;

    private final Function<EquipmentSlot, ItemStack> armor;
    private final ArmorStandRenderState stand = new ArmorStandRenderState();
    private float turn = 30;
    private float tilt = 15;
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
        this.hold(this.armor.apply(EquipmentSlot.MAINHAND));

        var rotation = new Quaternionf().rotationXYZ(
            (float) Math.toRadians(this.tilt), (float) Math.toRadians(this.turn), (float) Math.PI);
        // An entity's origin is at its feet. Turn it around its middle instead, one block up.
        var middle = new Vector3f(0, 1, 0).rotate(rotation).negate();
        context.entity(this.stand, Math.min(this.width / WIDE, this.height / TALL), middle, rotation, null,
            this.x, this.y, this.x + this.width, this.y + this.height);
    }

    private void hold(ItemStack tool) {
        var client = Minecraft.getInstance();
        this.stand.rightHandItemStack = tool;
        client.getItemModelResolver().updateForTopItem(this.stand.rightHandItemState, tool,
            ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, client.level, null, 0);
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

    @Override
    public boolean onMouseUp(MouseButtonEvent click) {
        this.dragging = false;
        return false;
    }
}
