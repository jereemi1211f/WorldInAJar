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
package gay.sylv.wij.impl.datagen;

import com.mojang.blaze3d.platform.NativeImage;
import gay.sylv.wij.api.block.BarkType;
import gay.sylv.wij.api.datagen.RuntimeResourcePack;
import gay.sylv.wij.impl.item.BarkItem;
import gay.sylv.wij.impl.item.Items;
import gay.sylv.wij.impl.util.Constants;
import gay.sylv.wij.impl.util.Initializable;
import gay.sylv.wij.impl.util.Pair;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static gay.sylv.wij.impl.datagen.RuntimeResourcePackImpl.generatedTag;
import static gay.sylv.wij.impl.util.Constants.modId;

public final class DynamicDataGenerator implements Initializable {
	public static final DynamicDataGenerator INSTANCE = new DynamicDataGenerator();
	
	private DynamicDataGenerator() {}
	
	@Override
	public void initialize() {
		BarkType.registerAll(BarkType.class);
	}
	
	public static final class ItemGenerator {
		private ItemGenerator() {}
		
		public static void registerBark(BarkType type) {
			Item barkItem = Registry.register(
					BuiltInRegistries.ITEM,
					type.getIdentifier(),
					new BarkItem(
							new Item.Properties().setId(ResourceKey.create(Registries.ITEM, type.getIdentifier())),
							type
					)
			);
			Items.BARK.put(type, barkItem);
		}
		
		public static void generateBarkTag(BarkType type) {
			String generatedTag = generatedTag(List.of(type.getIdentifier()), false);
			RuntimeResourcePack.getInstance().addItemTag(modId("bark"), generatedTag);
		}
		
		public static void generateModel(BarkType type) {
			String model;
			if (type == BarkType.SPRUCE) {
				model = String.format(
						"""
						{
							"parent": "item/generated",
							"textures": {
								"layer0": "%1$s"
							},
							"overrides": [
						 		{
						 			"predicate": {
						 				"custom_model_data": 1
						 			},
						 			"model": "minecraft:item/cooked_beef"
						 		}
						 	]
						}
						""", type.getResourceIdentifier("item"));
			} else {
				model = generatedModel(type.getResourceIdentifier("item"));
			}
			RuntimeResourcePack.getInstance().addModel(type.getResourceIdentifier("item"), model);
		}
		
		private static String generatedModel(Identifier id) {
			return String.format("""
              {
              	"parent": "item/generated",
              	"textures": {
              		"layer0": "%1$s"
              	}
              }
              """, id.toString());
		}
	}
	
	@Environment(EnvType.CLIENT)
	public static final class TextureGenerator {
		private TextureGenerator() {}
		
		public static void generate(RuntimeResourcePack rrp, List<PackResources> resources) {
			NativeImage barkMask = getTexture(rrp, "bark.png");
			
			Map<Identifier, IoSupplier<InputStream>> data = new HashMap<>();
			
			BarkType.getTypes().stream()
					.map(type -> {
						resources
								.forEach(packResources -> {
									packResources.listResources(
											PackType.CLIENT_RESOURCES,
											type.toFilePath().getNamespace(),
											type.toFilePath().getPath(),
											data::put
									);
									packResources.listResources(
											PackType.CLIENT_RESOURCES,
											type.toFilePath().getNamespace(),
											type.toFilePath().withSuffix(".mcmeta").getPath(),
											data::put
									);
								});
						
						NativeImage log;
						try {
							log = NativeImage.read(data.get(type.toFilePath()).get());
						} catch (IOException e) {
							throw new RuntimeException(e);
						}
						NativeImage darkenedLog = multiplyBrightness(log, 0.85f);
						
						if (type.isAnimated()) {
							try (var inputStream = data.get(type.toFilePath().withSuffix(".mcmeta")).get()) {
								rrp.addItemMcmeta(type.getIdentifier(), new String(inputStream.readAllBytes(), StandardCharsets.UTF_8));
							} catch (IOException e) {
								throw new RuntimeException(e);
							}
						}
						
						NativeImage expandedMask = expand(barkMask, log.getWidth(), log.getHeight());
						int shadowMask = ARGB.color(255, 0, 0, 255);
						maskImage(expandedMask, log);
						maskImage(log, darkenedLog, shadowMask);
						
						return new Pair<>(darkenedLog, type);
					})
					.forEach((pair) -> {
						NativeImage barkImage = pair.first();
						BarkType type = pair.second();
						rrp.addItemTexture(type.getIdentifier(), barkImage);
					});
		}
		
		private static @NotNull NativeImage getTexture(RuntimeResourcePack rrp, String texture) {
			IoSupplier<InputStream> inputStream = Objects.requireNonNull(rrp.getRootResource(texture));
			NativeImage image;
			try {
				image = NativeImage.read(inputStream.get());
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
			
			if (image.format() != NativeImage.Format.RGBA) {
				throwError(texture);
			}
			return image;
		}
		
		private static void throwError(String maskName) {
			throw new RuntimeException("World In a Jar's runtime resource generation has failed due to an incorrect image format! Please check ensure that `src/main/resources/rrp/" + maskName + "` is in RGBA format.");
		}
		
		public static NativeImage expand(NativeImage mask, int width, int height) {
			if (width == mask.getWidth() && height == mask.getHeight()) {
				return mask;
			}
			
			NativeImage newMask = new NativeImage(mask.format(), width, height, false);
			int[] pixels = mask.getPixels();
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					newMask.setPixel(x, y, pixels[(y * width + x) % pixels.length]);
				}
			}
			
			return newMask;
		}
		
		public static NativeImage multiplyBrightness(NativeImage texture, float multiply) {
			return texture.mappedCopy(pixel -> {
				int red = ARGB.red(pixel);
				int green = ARGB.green(pixel);
				int blue = ARGB.blue(pixel);
				int alpha = ARGB.alpha(pixel);
				return ARGB.color(alpha, (int) (red * multiply), (int) (green * multiply), (int) (blue * multiply));
			});
		}
		
		public static void maskImage(NativeImage mask, NativeImage texture) {
			maskImage(mask, texture, Constants.TEXTURE_MASK);
		}
		
		public static void maskImage(NativeImage mask, NativeImage texture, int maskColor) {
			int maskRed = ARGB.red(maskColor);
			int maskGreen = ARGB.green(maskColor);
			int maskBlue = ARGB.blue(maskColor);
			
			int[] pixels = mask.getPixels();
			int[] texturePixels = texture.getPixels();
			int width = texture.getWidth();
			for (int i = 0; i < texturePixels.length; i++) {
				int pixel = texturePixels[i];
				int color = pixels[i];
				int red = ARGB.red(color);
				int green = ARGB.green(color);
				int blue = ARGB.blue(color);
				int alpha = ARGB.alpha(color);
				
				if (red == maskRed && green == maskGreen && blue == maskBlue) {
					texturePixels[i] = ARGB.color(alpha, ARGB.red(pixel), ARGB.green(pixel), ARGB.blue(pixel));
				} else {
					texturePixels[i] = color;
				}
			}
			for (int i = 0; i < texturePixels.length; i++) {
				texture.setPixel(i % width, i / width, texturePixels[i]);
			}
		}
	}
}
