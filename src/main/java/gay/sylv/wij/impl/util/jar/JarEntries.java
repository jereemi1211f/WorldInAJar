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
package gay.sylv.wij.impl.util.jar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import gay.sylv.wij.impl.util.Constants;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.NotNull;

public class JarEntries extends SavedData {
	public static final String FILE_NAME = "jar_data";
	public static final Codec<JarEntries> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("jar_count", 0).forGetter(JarEntries::getJarCount)
	).apply(instance, JarEntries::new));
	public static final SavedDataType<JarEntries> TYPE = new SavedDataType<>(
			Constants.modId(FILE_NAME),
			JarEntries::new,
			CODEC,
			DataFixTypes.SAVED_DATA_RAIDS
	);
	
	private int jarCount;
	
	public JarEntries() {
		this.jarCount = 0;
	}
	
	public JarEntries(int jarCount) {
		this.jarCount = jarCount;
	}
	
	public int getJarCount() {
		return jarCount;
	}
	
	public @NotNull JarEntry getFreeJarEntry() {
		jarCount++;
		this.setDirty();
		return new JarEntry(jarCount - 1);
	}
}
