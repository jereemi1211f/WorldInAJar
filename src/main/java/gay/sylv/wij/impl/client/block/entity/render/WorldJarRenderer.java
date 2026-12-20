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
package gay.sylv.wij.impl.client.block.entity.render;

import com.mojang.blaze3d.vertex.PoseStack;
import gay.sylv.wij.api.block.JarContainmentBlock;
import gay.sylv.wij.impl.block.entity.WorldJarBlockEntity;
import gay.sylv.wij.impl.block.tag.BlockTags;
import gay.sylv.wij.impl.client.render.JarInternalsRenderer;
import gay.sylv.wij.impl.dimension.Dimensions;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renders the contents of a jar placed in the world.
 * <p>
 * 26.4 port: the old VBO-based builder was replaced by per-frame block submissions
 * ({@link SubmitNodeCollector#submitMovingBlock}). The block list is cached per jar and rebuilt
 * whenever {@link WorldJarBlockEntity#statesChanged} is set.
 */
@Environment(EnvType.CLIENT)
public class WorldJarRenderer implements BlockEntityRenderer<WorldJarBlockEntity, WorldJarRenderer.WorldJarRenderState> {
	private final BlockEntityRendererProvider.Context context;
	/**
	 * Cache of the visible blocks of each jar, invalidated through {@link WorldJarBlockEntity#statesChanged}.
	 */
	private static final Map<WorldJarBlockEntity, List<BlockEntry>> BLOCK_CACHE = new WeakHashMap<>();
	
	public WorldJarRenderer(BlockEntityRendererProvider.Context context) {
		this.context = context;
	}
	
	@Override
	public WorldJarRenderState createRenderState() {
		return new WorldJarRenderState();
	}
	
	@Override
	public void extractRenderState(
			WorldJarBlockEntity jar,
			WorldJarRenderState state,
			float partialTick,
			Vec3 cameraPosition,
			ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress
	) {
		BlockEntityRenderer.super.extractRenderState(jar, state, partialTick, cameraPosition, breakProgress);
		state.blocks = Collections.emptyList();
		state.renderRegion = null;
		if (jar.getLevel() != null && jar.getLevel().dimension().equals(Dimensions.JAR)) return;
		if (jar.renderChunkRegion == null) return;
		
		if (jar.statesChanged || !BLOCK_CACHE.containsKey(jar)) {
			jar.statesChanged = false;
			BLOCK_CACHE.put(jar, collectBlocks(jar));
		}
		
		state.blocks = BLOCK_CACHE.getOrDefault(jar, Collections.emptyList());
		state.renderRegion = jar.renderChunkRegion;
		state.visualScale = jar.getVisualScale();
	}
	
	private static List<BlockEntry> collectBlocks(WorldJarBlockEntity jar) {
		List<BlockEntry> entries = new ArrayList<>();
		jar.getChunkSections().forEach((pos, section) -> {
			BlockPos origin = section.getOrigin();
			for (int x = 0; x < 16; x++) {
				for (int y = 0; y < 16; y++) {
					for (int z = 0; z < 16; z++) {
						BlockState state = section.getBlockState(x, y, z);
						if (state.isAir()) continue;
						if (state.getBlock() instanceof JarContainmentBlock containmentBlock && !containmentBlock.renderInJar())
							continue; // Don't render jar container blocks.
						if (state.is(BlockTags.NAUGHTY_BLOCKS)) continue;
						if (state.getRenderShape() != RenderShape.MODEL) continue;
						entries.add(new BlockEntry(origin.offset(x, y, z).immutable(), state));
					}
				}
			}
		});
		return List.copyOf(entries);
	}
	
	@Override
	public void submit(
			WorldJarRenderState state,
			PoseStack poseStack,
			SubmitNodeCollector submitNodeCollector,
			CameraRenderState camera
	) {
		if (state.renderRegion == null || state.blocks.isEmpty()) return;
		
		poseStack.pushPose();
		// prevent z-fighting
		poseStack.scale(
				state.visualScale - 0.001f,
				state.visualScale - 0.001f,
				state.visualScale - 0.001f
		);
		poseStack.translate(
				0.001f,
				0.001f,
				0.001f
		);
		
		for (BlockEntry entry : state.blocks) {
			BlockPos blockPos = entry.pos();
			poseStack.pushPose();
			poseStack.translate(blockPos.getX(), blockPos.getY(), blockPos.getZ());
			JarInternalsRenderer.JarMovingBlockRenderState movingBlock = new JarInternalsRenderer.JarMovingBlockRenderState(state.renderRegion);
			movingBlock.blockPos = blockPos;
			movingBlock.randomSeedPos = blockPos;
			movingBlock.blockState = entry.state();
			submitNodeCollector.submitMovingBlock(poseStack, movingBlock, 0);
			poseStack.popPose();
		}
		
		poseStack.popPose();
	}
	
	public record BlockEntry(BlockPos pos, BlockState state) {}
	
	public static class WorldJarRenderState extends BlockEntityRenderState {
		public List<BlockEntry> blocks = Collections.emptyList();
		public @Nullable BlockAndTintGetter renderRegion;
		public float visualScale = 1.0f;
	}
}
