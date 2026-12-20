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
package gay.sylv.wij.impl.item;

import gay.sylv.wij.impl.item.tag.ItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class BedrockPickaxeItem extends Item {
	public BedrockPickaxeItem(Properties properties) {
		super(properties);
	}
	
	public static void dropBedrockShard(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miningEntity) {
		if (isBedrockMineable(level, state, miningEntity)) {
			ServerLevel serverLevel = (ServerLevel) level;
			int chance;
			if (stack.is(ItemTags.DESTROYS_UNBREAKABLE)) {
				chance = Mth.nextInt(serverLevel.getRandom(), 0, 2);
			} else if (stack.is(ItemTags.CHIPS_UNBREAKABLE)) {
				chance = serverLevel.getRandom().nextFloat() < 0.25F ? 1 : 0;
			} else {
				return;
			}
			level.setBlockAndUpdate(pos, gay.sylv.wij.impl.block.Blocks.CRACKED_BEDROCK.block().defaultBlockState());
			stack.hurtAndBreak(1, miningEntity, EquipmentSlot.MAINHAND);
			Block.popResource(level, pos, new ItemStack(Items.BEDROCK_SHARD, chance));
			level.playSound(null, pos, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.BLOCKS, 1.5F, 1.0F);
		}
	}
	
	public static boolean isBedrockMineable(Level level, BlockState state, LivingEntity miningEntity) {
		return level instanceof ServerLevel && state.is(Blocks.BEDROCK) && miningEntity instanceof Player player && !player.isCreative();
	}
}
