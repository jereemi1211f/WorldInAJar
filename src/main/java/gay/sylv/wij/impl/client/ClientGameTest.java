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
package gay.sylv.wij.impl.client;

import gay.sylv.wij.impl.block.Blocks;
import gay.sylv.wij.impl.block.entity.WorldJarBlockEntity;
import gay.sylv.wij.impl.component.Components;
import gay.sylv.wij.impl.dimension.Dimensions;
import gay.sylv.wij.impl.util.jar.JarEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * In-game smoke test for the {@code /jar} command tree. This class is only run by Loom's
 * {@code runClientGameTest} task.
 */
public final class ClientGameTest implements FabricClientGameTest {
	private static final String PLAYER = "Player0";
	
	@Override
	public void runTest(ClientGameTestContext context) {
		log("starting");
		try (TestSingleplayerContext singleplayer = context.worldBuilder()
				.setUseConsistentSettings(true)
				.create()) {
			TestServerContext server = singleplayer.getServer();
			server.waitFor(instance -> instance.getPlayerList().getPlayers().size() == 1);
			server.runOnServer(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayers().getFirst();
				instance.getPlayerList().op(player.nameAndId());
				player.setGameMode(GameType.CREATIVE);
			});
			log("player ready");
			
			// --- /jar outside of a jar -------------------------------------------------------
			checkCommand(server, "jar");
			checkCommand(server, "worldinajar");
			checkCommand(server, "wiaj");
			checkCommand(server, "jar create");
			checkCommand(server, "jar give " + PLAYER);
			checkCommand(server, "jar give Notch");
			checkCommand(server, "jar list");
			checkCommand(server, "jar selftest");
			checkCommand(server, "jar back");
			checkCommand(server, "jar exit");
			checkCommand(server, "jar admin");
			checkCommand(server, "jar admin info");
			checkCommand(server, "jar admin exit");
			checkCommand(server, "jar admin enter");
			checkCommand(server, "jar admin enter 999999");
			checkCommand(server, "jar unknown-subcommand");
			log("usage commands done");
			
			// --- /jar create gave a jar item -------------------------------------------------
			boolean hasJarItem = compute(server, player -> findJarItem(player, -1) != null);
			require(hasJarItem, "/jar create did not give a World Jar item");
			log("jar item present");
			
			// --- place the jar --------------------------------------------------------------
			PlacedJar placed = compute(server, ClientGameTest::placeJar);
			require(placed.id() >= 0, "placed jar has no id");
			log("placed jar id=" + placed.id());
			require(compute(server, player -> player.level().dimension().equals(placed.dimension())),
					"placing the jar changed the player's dimension");
			
			// --- /jar list and /jar admin info outside of the jar ---------------------------
			checkCommand(server, "jar list");
			checkCommand(server, "jar admin info");
			require(compute(server, player -> findJar(placed.id()) != null), "placed jar was not found by /jar list");
			log("list sees the jar");
			
			// --- enter via /jar admin enter -------------------------------------------------
			checkCommand(server, "jar admin enter " + placed.id());
			server.waitFor(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
				return player != null && player.level().dimension().equals(Dimensions.JAR);
			});
			log("player inside jar");
			require(compute(server, player -> {
				WorldJarBlockEntity jar = findJar(placed.id());
				return jar != null && jar.getLastHolder() != null && jar.getLastHolder().equals(player.getUUID());
			}), "entering the jar did not record the last holder");
			checkCommand(server, "jar admin info");
			
			// --- exit via /jar exit ---------------------------------------------------------
			checkCommand(server, "jar exit");
			server.waitFor(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
				return player != null && !player.level().dimension().equals(Dimensions.JAR);
			});
			log("player left jar");
			require(compute(server, player -> player.level().dimension().equals(placed.dimension())
							&& player.blockPosition().distManhattan(placed.pos()) <= 4),
					"/jar exit did not return the player next to the jar");
			
			// --- recall via the /jar back menu ----------------------------------------------
			checkCommand(server, "jar back");
			context.waitForScreen(ContainerScreen.class);
			log("recall menu open");
			server.runOnServer(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
				require(player != null, "Player is not online: " + PLAYER);
				player.containerMenu.clicked(0, 0, ContainerInput.PICKUP, player);
			});
			context.waitFor(minecraft -> minecraft.gui.screen() == null);
			require(compute(server, player -> isRecalled(player, placed)), "/jar back did not recall the jar");
			log("jar recalled via menu");
			
			// --- place again, then enter/exit via /jar admin --------------------------------
			PlacedJar replaced = compute(server, ClientGameTest::placeJar);
			require(replaced.id() == placed.id(), "placed jar lost its id");
			checkCommand(server, "jar admin enter " + replaced.id());
			server.waitFor(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
				return player != null && player.level().dimension().equals(Dimensions.JAR);
			});
			checkCommand(server, "jar admin exit");
			server.waitFor(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
				return player != null && !player.level().dimension().equals(Dimensions.JAR);
			});
			log("admin enter/exit done");
			
			// --- recall via /jar back <id> --------------------------------------------------
			checkCommand(server, "jar back " + replaced.id());
			require(compute(server, player -> isRecalled(player, replaced)), "/jar back <id> did not recall the jar");
			log("jar recalled via id");
			
			// --- /jar reload ----------------------------------------------------------------
			checkCommand(server, "jar reload");
			log("reload done");
			
			// --- /jar back on an empty inventory of hollow jars -----------------------------
			PlacedJar thirdJar = compute(server, ClientGameTest::placeJar);
			checkCommand(server, "jar admin enter " + thirdJar.id());
			server.waitFor(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
				return player != null && player.level().dimension().equals(Dimensions.JAR);
			});
			checkCommand(server, "jar back");
			context.waitForScreen(ContainerScreen.class);
			server.runOnServer(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
				require(player != null, "Player is not online: " + PLAYER);
				player.containerMenu.clicked(0, 0, ContainerInput.PICKUP, player);
			});
			context.waitFor(minecraft -> minecraft.gui.screen() == null);
			require(compute(server, player -> isRecalled(player, thirdJar)), "/jar back did not recall the jar while inside it");
			checkCommand(server, "jar exit");
			server.waitFor(instance -> {
				ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
				return player != null && !player.level().dimension().equals(Dimensions.JAR);
			});
			log("all checks done");
		}
		log("finished");
	}
	
	private static void log(String message) {
		System.out.println("[WIJ-TEST] " + message);
	}
	
	private static void require(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
	
	private static void checkCommand(TestServerContext server, String command) {
		server.runOnServer(instance -> {
			ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
			require(player != null, "Player is not online: " + PLAYER);
			try {
				instance.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
			} catch (Exception exception) {
				throw new AssertionError("Command failed: /" + command, exception);
			}
		});
		log("/" + command + " -> ok");
	}
	
	private static <T> T compute(TestServerContext server, ServerTask<T> task) {
		return server.computeOnServer(instance -> {
			ServerPlayer player = instance.getPlayerList().getPlayer(PLAYER);
			require(player != null, "Player is not online: " + PLAYER);
			return task.run(player);
		});
	}
	
	private interface ServerTask<T> {
		T run(ServerPlayer player);
	}
	
	private static boolean isRecalled(ServerPlayer player, PlacedJar jar) {
		ServerLevel level = player.level().getServer().getLevel(jar.dimension());
		boolean blockGone = level != null && level.getBlockState(jar.pos()).isAir();
		boolean itemPresent = findJarItem(player, jar.id()) != null;
		boolean noDrop = level == null || level.getEntitiesOfClass(
				ItemEntity.class,
				new net.minecraft.world.phys.AABB(jar.pos()).inflate(4),
				entity -> entity.getItem().is(Blocks.WORLD_JAR.item())
		).isEmpty();
		return blockGone && itemPresent && noDrop;
	}
	
	private static WorldJarBlockEntity findJar(int id) {
		for (var reference : new java.util.ArrayList<>(WorldJarBlockEntity.INSTANCES)) {
			WorldJarBlockEntity jar = reference.get();
			if (jar == null || jar.getJarEntry().id() != id) continue;
			Level level = jar.getLevel();
			if (level == null || level.isClientSide() || level.dimension().equals(Dimensions.JAR)) continue;
			return jar;
		}
		return null;
	}
	
	private static ItemStack findJarItem(ServerPlayer player, int id) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (!stack.is(Blocks.WORLD_JAR.item())) continue;
			if (id < 0) return stack;
			if (stack.has(Components.JAR_ENTRY_TYPE)) {
				JarEntry entry = stack.get(Components.JAR_ENTRY_TYPE);
				if (entry != null && entry.id() == id) return stack;
			}
		}
		return null;
	}
	
	private static PlacedJar placeJar(ServerPlayer player) {
		ItemStack stack = findJarItem(player, -1);
		require(stack != null, "No World Jar item in inventory");
		ServerLevel level = (ServerLevel) player.level();
		BlockPos pos = player.blockPosition().offset(2, 0, 0);
		BlockPos support = pos.below();
		level.setBlockAndUpdate(support, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(support), Direction.UP, support, false);
		BlockPlaceContext placeContext = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
		InteractionResult result = ((gay.sylv.wij.impl.block.item.WorldJarBlockItem) Blocks.WORLD_JAR.item()).place(placeContext);
		require(result.consumesAction(), "Could not place World Jar: " + result);
		// BlockItem.place does not consume the stack; mimic the vanilla use-on-block behaviour.
		stack.shrink(1);
		require(level.getBlockEntity(pos) instanceof WorldJarBlockEntity, "World Jar block entity was not created");
		WorldJarBlockEntity jar = (WorldJarBlockEntity) level.getBlockEntity(pos);
		return new PlacedJar(jar.getJarEntry().id(), level.dimension(), pos);
	}
	
	private record PlacedJar(int id, ResourceKey<Level> dimension, BlockPos pos) {}
}