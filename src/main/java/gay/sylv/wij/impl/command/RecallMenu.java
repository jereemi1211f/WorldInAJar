/**
 * World In a Jar
 * Copyright (C) 2024  VulpixelMC
 * <p>
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * <p>
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 * <p>
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package gay.sylv.wij.impl.command;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;

import java.util.List;

/**
 * The {@code /jar back} recall menu. Every click is cancelled; clicking a jar slot recalls that
 * jar into the viewer's inventory.
 */
public final class RecallMenu extends ChestMenu {
	private final List<Integer> jarIds;
	
	public RecallMenu(int containerId, Inventory inventory, Container container, int rows, List<Integer> jarIds) {
		super(typeFor(rows), containerId, inventory, container, rows);
		this.jarIds = jarIds;
	}
	
	private static MenuType<ChestMenu> typeFor(int rows) {
		return switch (rows) {
			case 1 -> MenuType.GENERIC_9x1;
			case 2 -> MenuType.GENERIC_9x2;
			case 3 -> MenuType.GENERIC_9x3;
			case 4 -> MenuType.GENERIC_9x4;
			case 5 -> MenuType.GENERIC_9x5;
			default -> MenuType.GENERIC_9x6;
		};
	}
	
	@Override
	public void clicked(int slotIndex, int buttonNum, ContainerInput containerInput, Player player) {
		// Cancel every click; only jar slots have an action.
		if (slotIndex >= 0 && slotIndex < this.jarIds.size() && player instanceof ServerPlayer serverPlayer) {
			int jarId = this.jarIds.get(slotIndex);
			serverPlayer.closeContainer();
			JarCommand.retrieve(serverPlayer, jarId);
		}
	}
}