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

import com.mojang.blaze3d.vertex.PoseStack;
import gay.sylv.wij.impl.block.tag.BlockTags;
import gay.sylv.wij.impl.dimension.Dimensions;
import gay.sylv.wij.impl.duck.RendererWithExternalBlockStates;
import gay.sylv.wij.impl.util.Initializable;
import gay.sylv.wij.impl.util.Instantiation;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintCache;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Renders the inside of a jar dimension (i.e. the outside world displayed inward).
 * <p>
 * 26.4 port: the old VBO-based immediate renderer no longer exists. Blocks are instead submitted
 * per-frame through {@link SubmitNodeCollector#submitMovingBlock} during {@code COLLECT_SUBMITS}.
 */
@Environment(EnvType.CLIENT)
public final class JarInternalsRenderer implements Initializable, BlockAndTintGetter, RendererWithExternalBlockStates {
	public static final JarInternalsRenderer INSTANCE = new JarInternalsRenderer();
	private static final BlockPos CENTER = new BlockPos(8, 8, 8);
	/**
	 * A cache of biome colors for calculating biome color.
	 */
	private final Map<ColorResolver, BlockTintCache> tintCache = JarRenderChunkRegion.createTintCache(
			BiomeColors.GRASS_COLOR_RESOLVER,
			BiomeColors.FOLIAGE_COLOR_RESOLVER,
			BiomeColors.DRY_FOLIAGE_COLOR_RESOLVER,
			BiomeColors.WATER_COLOR_RESOLVER
	);
	private PalettedContainer<BlockState> externalBlockStateContainer = Instantiation.blockStatePalettedContainer();
	/**
	 * Cached list of blocks to submit, rebuilt when {@link #rebuild} is set.
	 */
	private @Nullable List<JarInternalsRenderer.BlockEntry> cachedBlocks;
	private Vec3 jarCenter = Vec3.ZERO;
	
	private boolean rebuild = false;
	
	private JarInternalsRenderer() {}
	
	@Override
	public void initialize() {
		LevelRenderEvents.COLLECT_SUBMITS.register(JarInternalsRenderer::collectSubmits);
	}
	
	private static void collectSubmits(LevelSubmitContext context) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null) return;
		if (!client.player.level().dimension().equals(Dimensions.JAR)) return;
		
		if (INSTANCE.rebuild || INSTANCE.cachedBlocks == null) {
			INSTANCE.rebuild = false;
			INSTANCE.rebuildCache();
		}
		
		List<BlockEntry> blocks = INSTANCE.cachedBlocks;
		if (blocks == null || blocks.isEmpty()) return;
		
		Vec3 cameraPos = context.levelState().cameraRenderState != null ? context.levelState().cameraRenderState.pos : null;
		if (cameraPos == null) return;
		
		PoseStack poseStack = context.poseStack();
		SubmitNodeCollector collector = context.submitNodeCollector();
		
		poseStack.pushPose();
		Vec3 distCenterToCamera = INSTANCE.worldinajar$getCenterOfJar().subtract(cameraPos);
		poseStack.translate(distCenterToCamera.x, distCenterToCamera.y, distCenterToCamera.z);
		poseStack.scale(64.0f, 64.0f, 64.0f);
		poseStack.scale(1.0f + 0.05f, 1.0f + 0.05f, 1.0f + 0.05f); // prevent terrain from clipping inside the jar
		poseStack.translate(-8.5f, -8.5f, -8.5f); // translate to the jar's location
		
		for (BlockEntry entry : blocks) {
			BlockPos blockPos = entry.pos();
			poseStack.pushPose();
			poseStack.translate(blockPos.getX(), blockPos.getY(), blockPos.getZ());
			JarMovingBlockRenderState movingBlock = new JarMovingBlockRenderState(INSTANCE);
			movingBlock.blockPos = blockPos;
			movingBlock.randomSeedPos = blockPos;
			movingBlock.blockState = entry.state();
			collector.submitMovingBlock(poseStack, movingBlock, 0);
			poseStack.popPose();
		}
		
		poseStack.popPose();
	}
	
	private void rebuildCache() {
		List<BlockEntry> entries = new ArrayList<>();
		for (int x = 0; x < 16; x++) {
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					BlockPos blockPos = new BlockPos(x, y, z);
					if (blockPos.equals(CENTER)) continue;
					BlockState state = externalBlockStateContainer.get(x, y, z);
					if (state.isAir()) continue;
					if (state.is(BlockTags.NAUGHTY_BLOCKS)) continue;
					if (state.getRenderShape() != RenderShape.MODEL) continue;
					entries.add(new BlockEntry(blockPos.immutable(), state));
				}
			}
		}
		cachedBlocks = List.copyOf(entries);
	}
	
	public static void setRebuild(boolean rebuild) {
		INSTANCE.rebuild = rebuild;
	}
	
	@Override
	public CardinalLighting cardinalLighting() {
		return Objects.requireNonNull(Minecraft.getInstance().level).cardinalLighting();
	}
	
	@Override
	public @NotNull LevelLightEngine getLightEngine() {
		return Objects.requireNonNull(Minecraft.getInstance().level).getLightEngine();
	}
	
	@Override
	public int getBlockTint(BlockPos blockPos, ColorResolver colorResolver) {
		BlockTintCache cache = tintCache.get(colorResolver);
		return cache != null ? cache.getColor(blockPos) : -1;
	}
	
	@Override
	public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
		return null;
	}
	
	@Override
	public @NotNull BlockState getBlockState(BlockPos pos) {
		if (pos.getX() > 15 || pos.getX() < 0 || pos.getY() > 15 || pos.getY() < 0 || pos.getZ() > 15 || pos.getZ() < 0) return Blocks.AIR.defaultBlockState();
		return externalBlockStateContainer.get(pos.getX(), pos.getY(), pos.getZ());
	}
	
	@Override
	public @NotNull FluidState getFluidState(BlockPos pos) {
		if (pos.getX() > 15 || pos.getX() < 0 || pos.getY() > 15 || pos.getY() < 0 || pos.getZ() > 15 || pos.getZ() < 0) return Blocks.AIR.defaultBlockState().getFluidState();
		return externalBlockStateContainer.get(pos.getX(), pos.getY(), pos.getZ()).getFluidState();
	}
	
	@Override
	public int getHeight() {
		return 16;
	}
	
	@Override
	public int getMinY() {
		return -64;
	}
	
	@Override
	public PalettedContainer<BlockState> worldinajar$getExternalBlockStateContainer() {
		return externalBlockStateContainer;
	}
	
	@Override
	public void worldinajar$setExternalBlockStateContainer(PalettedContainer<BlockState> externalBlockStateContainer) {
		this.externalBlockStateContainer = externalBlockStateContainer;
		this.cachedBlocks = null;
	}
	
	@Override
	public Vec3 worldinajar$getCenterOfJar() {
		return jarCenter;
	}
	
	@Override
	public void worldinajar$setCenterOfJar(Vec3 centerOfJar) {
		this.jarCenter = centerOfJar;
	}
	
	public record BlockEntry(BlockPos pos, BlockState state) {}
	
	/**
	 * A {@link MovingBlockRenderState} that delegates world lookups (face culling, ambient occlusion,
	 * biome tints, lighting) to an arbitrary {@link BlockAndTintGetter}.
	 */
	@Environment(EnvType.CLIENT)
	public static final class JarMovingBlockRenderState extends MovingBlockRenderState {
		private final BlockAndTintGetter getter;
		
		public JarMovingBlockRenderState(BlockAndTintGetter getter) {
			this.getter = getter;
		}
		
		@Override
		public CardinalLighting cardinalLighting() {
			return getter.cardinalLighting();
		}
		
		@Override
		public @NotNull LevelLightEngine getLightEngine() {
			return getter.getLightEngine();
		}
		
		@Override
		public int getBlockTint(BlockPos pos, ColorResolver color) {
			return getter.getBlockTint(pos, color);
		}
		
		@Override
		public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
			return getter.getBlockEntity(pos);
		}
		
		@Override
		public @NotNull BlockState getBlockState(BlockPos pos) {
			return getter.getBlockState(pos);
		}
		
		@Override
		public @NotNull FluidState getFluidState(BlockPos pos) {
			return getter.getFluidState(pos);
		}
		
		@Override
		public int getHeight() {
			return getter.getHeight();
		}
		
		@Override
		public int getMinY() {
			return getter.getMinY();
		}
	}
}
