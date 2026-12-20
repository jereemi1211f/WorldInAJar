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
package gay.sylv.wij.mixin;

import gay.sylv.wij.impl.block.Blocks;
import gay.sylv.wij.impl.dimension.Dimensions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {
	@Shadow
	@Final
	private Minecraft minecraft;
	
	/**
	 * 26.4 port: {@code Item#canAttackBlock} no longer exists; the method now uses
	 * {@code ItemStack#canDestroyBlock}. Injecting at HEAD avoids depending on that call site.
	 */
	@Inject(
			method = "destroyBlock",
			at = @At("HEAD"),
			cancellable = true
	)
	private void dontDestroyWorldJar(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (this.minecraft.level != null && this.minecraft.level.dimension().equals(Dimensions.JAR)) {
			BlockState state = this.minecraft.level.getBlockState(pos);
			if (state.is(Blocks.WORLD_JAR.block())) {
				cir.setReturnValue(false);
				cir.cancel();
			}
		}
	}
}
