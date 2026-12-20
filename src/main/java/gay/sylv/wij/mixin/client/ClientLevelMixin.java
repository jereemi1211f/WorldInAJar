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
package gay.sylv.wij.mixin.client;

import gay.sylv.wij.impl.dimension.Dimensions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {
	@Unique
	private static final WorldBorder JAR_WORLD_BORDER = new WorldBorder() {
		@Override
		public void setSize(double size) {}
		
		@Override
		public void lerpSizeBetween(double from, double to, long ticks, long gameTime) {}
		
		@Override
		public void applyInitialSettings(long gameTime) {}
		
		@Override
		public void setCenter(double x, double z) {}
		
		@Override
		public void tick() {}
	};
	
	@Inject(method = "getWorldBorder", at = @At("HEAD"), cancellable = true)
	private void worldinajar$jarWorldBorder(CallbackInfoReturnable<WorldBorder> cir) {
		ClientLevel self = (ClientLevel) (Object) this;
		if (self.dimension().equals(Dimensions.JAR)) {
			cir.setReturnValue(JAR_WORLD_BORDER);
		}
	}
}
