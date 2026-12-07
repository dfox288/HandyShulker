package dev.handy.mods.handyshulker.client.mixin;

import dev.handy.mods.handyshulker.client.ShulkerMouseActions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes slot scroll / click / hover-end events to our ShulkerMouseActions so
 * scrolling over a shulker box selects an item.
 *
 * Up to 26.3 the container screen held a list of ItemSlotMouseActions that mods
 * could add to. 26.4 moved slots into SlotWidgets, each with one hard-wired
 * BundleMouseActions, so we dispatch to ours ahead of it with the same rules
 * the 26.3 screen used (match first, scroll consumes, hover-end/click notify).
 */
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin {

	@Unique
	private static ShulkerMouseActions handyshulker$actions;

	@Shadow
	public abstract Slot slot();

	@Unique
	private static ShulkerMouseActions handyshulker$actions() {
		if (handyshulker$actions == null) {
			handyshulker$actions = new ShulkerMouseActions(Minecraft.getInstance());
		}
		return handyshulker$actions;
	}

	@Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"), cancellable = true)
	private void handyshulker$onScroll(double x, double y, double scrollX, double scrollY,
			CallbackInfoReturnable<Boolean> cir) {
		Slot slot = this.slot();
		if (!slot.hasItem()) return;
		ShulkerMouseActions actions = handyshulker$actions();
		if (actions.matches(slot) && actions.onMouseScrolled(scrollX, scrollY, slot.index, slot.getItem())) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "onStopHovering()V", at = @At("HEAD"))
	private void handyshulker$onStopHovering(CallbackInfo ci) {
		Slot slot = this.slot();
		ShulkerMouseActions actions = handyshulker$actions();
		if (slot.hasItem() && actions.matches(slot)) {
			actions.onStopHovering(slot);
		}
	}

	@Inject(method = "clickSlot(Lnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"))
	private void handyshulker$onClick(ContainerInput input, CallbackInfo ci) {
		Slot slot = this.slot();
		ShulkerMouseActions actions = handyshulker$actions();
		if (slot.hasItem() && actions.matches(slot)) {
			actions.onSlotClicked(slot, input);
		}
	}
}
