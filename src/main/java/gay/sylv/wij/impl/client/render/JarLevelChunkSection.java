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
package gay.sylv.wij.impl.client.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import java.util.function.Predicate;

/**
 * A 16x16x16 sub-chunk of a jar.
 * <p>
 * 26.4 port: the per-section {@code VertexBuffer}s were removed; rendering now happens through
 * per-frame submissions in {@link JarInternalsRenderer} / {@link gay.sylv.wij.impl.client.block.entity.render.WorldJarRenderer}.
 * @author sylv
 */
public class JarLevelChunkSection {
	/**
	 * The bottom-south-west corner of the chunk. <b>Note</b>: This is automatically aligned to a 16x16x16 grid.
	 */
	private final BlockPos origin;
	private boolean hasBuilt = false;
	private PalettedContainer<BlockState> blockStates;
	
	/**
	 * @param offset The position of the chunk in 3-dimensions.
	 */
	public JarLevelChunkSection(SectionPos offset, boolean isClient) {
		this(
				offset,
				isClient,
				// set empty BlockState container
				new PalettedContainer<>(
						Blocks.AIR.defaultBlockState(),
						Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY)
				)
		);
	}
	
	/**
	 * @param offset The position of the chunk in 3-dimensions.
	 */
	public JarLevelChunkSection(SectionPos offset, boolean isClient, PalettedContainer<BlockState> blockStates) {
		origin = new BlockPos(offset.getX() * 16, offset.getY() * 16, offset.getZ() * 16);
		this.blockStates = blockStates;
	}
	
	/**
	 * Determines if any {@link BlockState}s adhere to the predicate.
	 * @author sylv
	 */
	public boolean maybeHas(Predicate<BlockState> predicate) {
		return blockStates.maybeHas(predicate);
	}
	
	/**
	 * @return the {@link BlockState} at the given {@link BlockPos}.
	 * @author sylv
	 */
	public BlockState getBlockState(int x, int y, int z) {
		return blockStates.get(x, y, z);
	}
	
	public void setBlockState(int x, int y, int z, BlockState state) {
		blockStates.set(x, y, z, state);
	}
	
	public boolean isHasBuilt() {
		return hasBuilt;
	}
	
	public void setHasBuilt(boolean hasBuilt) {
		this.hasBuilt = hasBuilt;
	}
	
	public BlockPos getOrigin() {
		return origin;
	}
	
	public void setBlockStates(PalettedContainer<BlockState> blockStates) {
		this.blockStates = blockStates;
	}
	
	public PalettedContainer<BlockState> getBlockStates() {
		return this.blockStates;
	}
}
