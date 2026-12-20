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
package gay.sylv.wij.impl.item.tool.tier;

import gay.sylv.wij.impl.block.tag.BlockTags;
import gay.sylv.wij.impl.item.tag.ItemTags;
import net.minecraft.world.item.ToolMaterial;

public final class BedrockTier {
	public static final ToolMaterial INSTANCE = new ToolMaterial(
			BlockTags.INCORRECT_FOR_BEDROCK_TOOL,
			// 2031 is the netherite tier uses in 1.21
			2031 * 3,
			10.0F,
			3.5F,
			10,
			ItemTags.BEDROCK_TOOL_MATERIALS
	);
	
	private BedrockTier() {}
}
