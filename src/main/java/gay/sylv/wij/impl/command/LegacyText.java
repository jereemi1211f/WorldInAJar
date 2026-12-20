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

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Converts legacy {@code §}-coded strings into styled components, matching the text used by the
 * reference commands.
 */
public final class LegacyText {
	private LegacyText() {}
	
	public static Component legacy(String input) {
		MutableComponent root = Component.empty();
		Style style = Style.EMPTY;
		StringBuilder run = new StringBuilder();
		
		for (int i = 0; i < input.length(); i++) {
			char character = input.charAt(i);
			if (character == '\u00a7' && i + 1 < input.length()) {
				if (!run.isEmpty()) {
					root.append(Component.literal(run.toString()).withStyle(style));
					run.setLength(0);
				}
				
				ChatFormatting formatting = ChatFormatting.getByCode(input.charAt(++i));
				if (formatting == null) {
					style = Style.EMPTY;
				} else {
					style = Style.EMPTY.applyFormat(formatting);
				}
			} else {
				run.append(character);
			}
		}
		
		if (!run.isEmpty()) {
			root.append(Component.literal(run.toString()).withStyle(style));
		}
		
		return root;
	}
}