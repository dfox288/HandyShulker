package dev.handy.mods.handyshulker.gametest;

import dev.handy.mods.handyshulker.ShulkerSelectionManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.Items;

/**
 * Real-client check of the scroll-to-select path, which 26.4 moved from the container
 * screen into per-slot widgets: hovering a filled shulker box and scrolling must select
 * one of its items.
 */
public class ShulkerClientGameTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:shulker_box["
					+ "container=[{slot:0,item:{id:\"minecraft:diamond\",count:5}},"
					+ "{slot:1,item:{id:\"minecraft:apple\",count:3}},"
					+ "{slot:2,item:{id:\"minecraft:torch\",count:16}}]]");
			context.waitFor(mc -> mc.player.getInventory().getItem(0).is(Items.SHULKER_BOX));

			context.getInput().pressKey(options -> options.keyInventory);
			context.waitForScreen(InventoryScreen.class);
			context.waitTick();

			// Hover the shulker box slot with the real cursor.
			int slotIndex = context.computeOnClient(mc -> shulkerWidget(mc).slot().index);
			double[] pos = context.computeOnClient(mc -> {
				SlotWidget w = shulkerWidget(mc);
				double s = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
				return new double[]{(w.getX() + w.getWidth() / 2.0) * s, (w.getY() + w.getHeight() / 2.0) * s};
			});
			context.getInput().setCursorPos(pos[0], pos[1]);
			context.waitTicks(2);
			context.takeScreenshot("handyshulker-1-hover");

			check(selection(context, slotIndex) < 0, "nothing should be selected before scrolling");
			context.getInput().scroll(-1);
			context.waitTicks(2);
			int first = selection(context, slotIndex);
			check(first >= 0, "scrolling over the shulker box should select an item, selection=" + first);
			context.getInput().scroll(-1);
			context.waitTicks(2);
			int second = selection(context, slotIndex);
			check(second >= 0 && second != first, "a second scroll should move the selection, " + first + " -> " + second);
			context.takeScreenshot("handyshulker-2-scrolled");

			context.setScreen(() -> null);
		}
	}

	private static int selection(ClientGameTestContext context, int slotIndex) {
		return context.computeOnClient(mc ->
				((ShulkerSelectionManager) mc.player.containerMenu).handyshulker$getSelection(slotIndex));
	}

	private static SlotWidget shulkerWidget(Minecraft mc) {
		AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
		for (GuiEventListener child : screen.children()) {
			if (child instanceof ContainerEventHandler group) {
				for (GuiEventListener inner : group.children()) {
					if (inner instanceof SlotWidget w && w.slot().getItem().is(Items.SHULKER_BOX)) return w;
				}
			}
		}
		throw new AssertionError("no slot widget holds the shulker box");
	}

	private static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}
}
