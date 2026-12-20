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
package gay.sylv.wij.impl.block;

import gay.sylv.wij.impl.Main;
import gay.sylv.wij.impl.block.entity.WorldJarBlockEntity;
import gay.sylv.wij.impl.block.entity.type.BlockEntityHolder;
import gay.sylv.wij.impl.block.item.CreativePlacedBlockItem;
import gay.sylv.wij.impl.block.item.WorldJarBlockItem;
import gay.sylv.wij.impl.client.block.entity.render.WorldJarRenderer;
import gay.sylv.wij.impl.util.Conversions;
import gay.sylv.wij.impl.util.Initializable;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.material.MapColor;
import org.jetbrains.annotations.NotNull;

import static gay.sylv.wij.impl.util.Constants.modId;

public final class Blocks implements Initializable {
	public static final Blocks INSTANCE = new Blocks();
	public static final float INFINITE_EXPLOSION_RESISTANCE = 3_600_000;
	
	public static BlockEntityHolder<BlockItem, WorldJarBlockEntity> WORLD_JAR;
	public static BlockHolder<BlockItem> SUSSYSTONE;
	public static BlockHolder<BlockItem> REINFORCED_ECHNOPLAST;
	public static BlockHolder<BlockItem> CORK_BLOCK;
	public static BlockHolder<BlockItem> CRACKED_BEDROCK;
	
	private Blocks() {}
	
	@Override
	public void initialize() {
		WORLD_JAR = registerBlockEntityItem(
				"world_jar",
				new WorldJarBlockEntity.WorldJarBlock(
						BlockBehaviour.Properties.of()
								.mapColor(MapColor.STONE)
								.strength(3.0F)
								.sound(BlockSoundSets.METAL)
								.noOcclusion()
								.isRedstoneConductor(net.minecraft.world.level.block.Blocks::never)
								.isViewBlocking((state, level, pos, box) -> false)
								.setId(blockKey("world_jar"))
				),
				WorldJarBlockEntity::new,
				WorldJarBlockItem::new,
				new Item.Properties()
		);
		
		SUSSYSTONE = register(
				"sussystone",
				new Block(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.COBBLESTONE).setId(blockKey("sussystone")))
		);
		
		REINFORCED_ECHNOPLAST = registerCreativePlaced(
				"reinforced_echnoplast",
				new TransparentJarContainmentBlock(
						BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.GLASS)
								.mapColor(MapColor.COLOR_GRAY)
								.strength(-1.0F, INFINITE_EXPLOSION_RESISTANCE)
								.setId(blockKey("reinforced_echnoplast"))
				)
		);
		
		CORK_BLOCK = registerCreativePlaced(
				"cork_block",
				new TransparentJarContainmentBlock(
						BlockBehaviour.Properties.of()
								.mapColor(MapColor.WOOD)
								.sound(BlockSoundSets.NETHER_WOOD)
								.noOcclusion()
								.strength(REINFORCED_ECHNOPLAST.block().defaultDestroyTime(), REINFORCED_ECHNOPLAST.block().getExplosionResistance())
								.isRedstoneConductor(net.minecraft.world.level.block.Blocks::never)
								.setId(blockKey("cork_block"))
				)
		);
		
		CRACKED_BEDROCK = register(
				"cracked_bedrock",
				new Block(
						BlockBehaviour.Properties.of()
								.mapColor(MapColor.STONE)
								.instrument(NoteBlockInstrument.BASEDRUM)
								.strength(-1.0F, 3600000.0F)
								.isValidSpawn(net.minecraft.world.level.block.Blocks::never)
								.setId(blockKey("cracked_bedrock"))
				)
		);
		
		if (Main.isClient()) {
			BlockRendering.INSTANCE.initialize();
		}
	}
	
	private static ResourceKey<Block> blockKey(@NotNull String id) {
		return ResourceKey.create(Registries.BLOCK, modId(id));
	}
	
	private static Block registerBlock(@NotNull String id, Block block) {
		return Registry.register(BuiltInRegistries.BLOCK, blockKey(id), block);
	}
	
	private static ResourceKey<Item> itemKey(@NotNull String id) {
		return ResourceKey.create(Registries.ITEM, modId(id));
	}
	
	private static BlockHolder<BlockItem> registerCreativePlaced(@NotNull String id, Block block) {
		return register(id, block, new CreativePlacedBlockItem(block, new Item.Properties().setId(itemKey(id))));
	}
	
	private static BlockHolder<BlockItem> register(@NotNull String id, Block block) {
		return register(id, block, new BlockItem(block, new Item.Properties().setId(itemKey(id))));
	}
	
	private static <I extends Item> BlockHolder<I> register(@NotNull String id, Block block, I item) {
		block = registerBlock(id, block);
		item = Registry.register(BuiltInRegistries.ITEM, itemKey(id), item);
		return new BlockHolder<>(block, item);
	}
	
	private static <I extends BlockItem, BE extends BlockEntity> BlockEntityHolder<I, BE> registerBlockEntityItem(@NotNull String id, Block block, BlockEntityType.BlockEntitySupplier<BE> supplier, BlockItemSupplier<I> item, Item.Properties itemProperties) {
		itemProperties.setId(itemKey(id));
		BlockHolder<I> holder = register(id, block, item.create(block, itemProperties));
		BlockEntityType<BE> type = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, modId(id), FabricBlockEntityTypeBuilder.<BE>create(supplier::create, block).build());
		return Conversions.convert(holder, type);
	}
	
	private static <BE extends BlockEntity> BlockEntityHolder<BlockItem, BE> registerBlockEntityItem(@NotNull String id, Block block, BlockEntityType.BlockEntitySupplier<BE> supplier) {
		return registerBlockEntityItem(id, block, supplier, BlockItem::new, new Item.Properties());
	}
	
	public static final class BlockRendering implements Initializable {
		public static final BlockRendering INSTANCE = new BlockRendering();
		
		private BlockRendering() {}
		
		@Override
		public void initialize() {
			register(WORLD_JAR, WorldJarRenderer::new);
		}
		
		@SuppressWarnings({"unchecked", "rawtypes"})
		private static <I extends Item, BE extends BlockEntity, S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState> void register(@NotNull BlockEntityHolder<I, BE> holder, BlockEntityRendererProvider<BE, S> rendererProvider) {
			BlockEntityRenderers.register((WritableRegistry) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, holder.type(), rendererProvider);
		}
	}
	
	@FunctionalInterface
	public interface BlockItemSupplier<T extends BlockItem> {
		T create(Block block, Item.Properties properties);
	}
}
