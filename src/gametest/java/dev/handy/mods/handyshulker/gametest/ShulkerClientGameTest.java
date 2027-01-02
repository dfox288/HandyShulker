package dev.handy.mods.handyshulker.gametest;

import dev.handy.mods.handyshulker.HandyContainers;
import dev.handy.mods.handyshulker.ShulkerSelectionManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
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

			check(HandyContainers.serverHasMod, "singleplayer must count as a server with the mod");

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
			context.takeScreenshot("handyshulker-1b-first");
			check(first >= 0, "scrolling over the shulker box should select an item, selection=" + first);
			context.getInput().scroll(-1);
			context.waitTicks(2);
			int second = selection(context, slotIndex);
			check(second >= 0 && second != first, "a second scroll should move the selection, " + first + " -> " + second);
			context.takeScreenshot("handyshulker-2-scrolled");

			// Scrolling up must move the selection too (natural scrolling sends positive values).
			context.getInput().scroll(1);
			context.waitTicks(2);
			int up = selection(context, slotIndex);
			check(up >= 0 && up != second, "scrolling up should move the selection, " + second + " -> " + up);

			// Trackpads send many small steps; together they must move the selection.
			for (int i = 0; i < 8; i++) {
				context.getInput().scroll(-0.25);
				context.waitTick();
			}
			context.waitTicks(2);
			int fine = selection(context, slotIndex);
			System.out.println("[handyshulker-gametest] selections " + first + " " + second + " " + up + " " + fine);
			check(fine >= 0 && fine != up, "small scroll steps should move the selection, " + up + " -> " + fine);

			// On a server without the mod the interactions are switched off: scrolling selects nothing.
			context.runOnClient(mc -> {
				((ShulkerSelectionManager) mc.player.containerMenu).handyshulker$setSelection(slotIndex, -1);
				HandyContainers.serverHasMod = false;
			});
			context.getInput().scroll(-1);
			context.waitTicks(2);
			int without = selection(context, slotIndex);
			context.runOnClient(mc -> HandyContainers.serverHasMod = true);
			check(without < 0, "scrolling must not select anything when the server lacks the mod, selection=" + without);

			context.setScreen(() -> null);

			// Creative mode uses its own inventory screen; the hotbar shows in every tab.
			world.getServer().runCommand("gamemode creative @a");
			context.waitTicks(5);
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitFor(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?>);
			context.waitTicks(2);
			int[] creative = scrollThreeTimes(context, "handyshulker-4-creative");
			System.out.println("[handyshulker-gametest] creative selections " + creative[0] + " " + creative[1] + " " + creative[2]);
			check(creative[0] >= 0 && creative[1] != creative[0] && creative[2] != creative[1],
					"scrolling in creative should move the selection, " + creative[0] + " " + creative[1] + " " + creative[2]);
			context.setScreen(() -> null);
		}

		// A dedicated server with the mod is detected as such.
		try (TestDedicatedServerContext server = context.worldBuilder().createServer();
				TestDedicatedServerConnection connection = server.connect()) {
			context.waitTicks(5);
			check(HandyContainers.serverHasMod, "a dedicated server with the mod should enable the interactions");

			// Scrolling must work on a dedicated server too (issue #31).
			server.runCommand("gamemode survival @a");
			server.runCommand("item replace entity @a hotbar.0 with minecraft:shulker_box["
					+ "container=[{slot:0,item:{id:\"minecraft:diamond\",count:5}},"
					+ "{slot:1,item:{id:\"minecraft:apple\",count:3}},"
					+ "{slot:2,item:{id:\"minecraft:torch\",count:16}}]]");
			context.waitFor(mc -> mc.player != null && mc.player.getInventory().getItem(0).is(Items.SHULKER_BOX));
			context.getInput().pressKey(options -> options.keyInventory);
			context.waitForScreen(InventoryScreen.class);
			context.waitTick();
			int slot = context.computeOnClient(mc -> shulkerWidget(mc).slot().index);
			double[] p = context.computeOnClient(mc -> {
				SlotWidget w = shulkerWidget(mc);
				double s = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
				return new double[]{(w.getX() + w.getWidth() / 2.0) * s, (w.getY() + w.getHeight() / 2.0) * s};
			});
			context.getInput().setCursorPos(p[0] + 1, p[1] + 1);
			context.waitTicks(2);
			int[] seen = new int[3];
			for (int i = 0; i < 3; i++) {
				context.getInput().scroll(-1);
				context.waitTicks(5);
				seen[i] = selection(context, slot);
			}
			context.takeScreenshot("handyshulker-3-dedicated");
			System.out.println("[handyshulker-gametest] dedicated selections " + seen[0] + " " + seen[1] + " " + seen[2]);
			check(seen[0] >= 0 && seen[1] != seen[0] && seen[2] != seen[1],
					"scrolling on a dedicated server should move the selection, " + seen[0] + " " + seen[1] + " " + seen[2]);
			context.setScreen(() -> null);
		}

		// A vanilla server is detected as lacking the mod. Needs a running vanilla 26.4 server in
		// offline mode without whitelist; set HANDYSHULKER_VANILLA_PORT=<port>.
		String vanillaPort = System.getenv("HANDYSHULKER_VANILLA_PORT");
		if (vanillaPort != null) {
			context.runOnClient(mc -> ConnectScreen.startConnecting(new TitleScreen(), mc,
					ServerAddress.parseString("localhost:" + vanillaPort),
					new ServerData("vanilla", "localhost:" + vanillaPort, ServerData.Type.OTHER), false, null));
			context.waitFor(mc -> mc.level != null && mc.player != null);
			context.waitTicks(20);
			check(!HandyContainers.serverHasMod, "a vanilla server must switch the interactions off");
			System.out.println("[handyshulker-gametest] vanilla server detected");
			context.runOnClient(mc -> mc.disconnectWithProgressScreen());
			context.waitFor(mc -> mc.level == null);
			context.setScreen(TitleScreen::new);
		}
	}

	private static int[] scrollThreeTimes(ClientGameTestContext context, String shot) {
		int slot = context.computeOnClient(mc -> shulkerWidget(mc).slot().index);
		double[] p = context.computeOnClient(mc -> {
			SlotWidget w = shulkerWidget(mc);
			double s = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
			return new double[]{(w.getX() + w.getWidth() / 2.0) * s, (w.getY() + w.getHeight() / 2.0) * s};
		});
		context.getInput().setCursorPos(p[0] + 1, p[1] + 1);
		context.waitTicks(2);
		int[] seen = new int[3];
		for (int i = 0; i < 3; i++) {
			context.getInput().scroll(-1);
			context.waitTicks(5);
			seen[i] = selection(context, slot);
		}
		context.takeScreenshot(shot);
		return seen;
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
