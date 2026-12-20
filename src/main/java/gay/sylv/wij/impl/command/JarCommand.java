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
package gay.sylv.wij.impl.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import gay.sylv.wij.impl.block.Blocks;
import gay.sylv.wij.impl.block.entity.WorldJarBlockEntity;
import gay.sylv.wij.impl.component.Components;
import gay.sylv.wij.impl.dimension.Dimensions;
import gay.sylv.wij.impl.duck.PlayerWithEnteredJar;
import gay.sylv.wij.impl.network.Networking;
import gay.sylv.wij.impl.network.ServerPackets;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Registers and implements the {@code /jar} command tree (aliases {@code /worldinajar} and
 * {@code /wiaj}), matching the reference commands.
 */
public final class JarCommand {
	private static final String PLAYERS_ONLY = "§cPlayers only.";
	private static final String NO_PERMISSION = "§cYou do not have permission.";
	private static final String CREATED_BLANK_JAR = "§aCreated a blank World Jar.";
	private static final String USAGE_GIVE = "§cUsage: /jar give <player>";
	private static final String PLAYER_NOT_ONLINE = "§cPlayer is not online.";
	private static final String INVENTORY_FULL = "§cYour inventory is full.";
	private static final String GAVE_JAR_PREFIX = "§aGave a World Jar to ";
	private static final String GAVE_JAR_SUFFIX = ".";
	private static final String RELOADED = "§aWorldInAJar configuration and records reloaded.";
	private static final String NOT_INSIDE_JAR = "§cYou are not inside a jar.";
	private static final String DOOR_CLOGGED = "§cThe jar door is clogged. You cannot leave.";
	private static final String USAGE = "§6/jar create, /jar give <player>, /jar list, /jar reload, /jar exit, /jar back, /jar admin <info|enter|exit>";
	private static final String ADMIN_USAGE = "§6/jar admin info, /jar admin enter <jar id or name>, /jar admin exit";
	private static final String USAGE_ADMIN_ENTER = "§cUsage: /jar admin enter <jar id or name>";
	private static final String NO_JAR_MATCHES = "§cNo jar matches that id or name.";
	private static final String JAR_NOT_READY = "§cThat jar world is not ready yet. Please wait.";
	private static final String ENTERED_JAR_PREFIX = "§aEntered jar ";
	private static final String ENTERED_JAR_SUFFIX = ".";
	private static final String COULD_NOT_TELEPORT_OUT = "§cCould not teleport you out of the jar.";
	private static final String FORCED_OUT = "§aYou were forced out of the jar.";
	private static final String BACK_NONE = "§cNo jars remember you as their last holder.";
	private static final String BACK_JAR_GONE = "§cThat jar no longer exists.";
	private static final String BACK_NOT_HOLDER = "§cThat jar no longer remembers you as its last holder.";
	private static final String BACK_RETRIEVED = "§aRetrieved a world jar into your inventory.";
	private static final String SELFTEST_STARTED = "§aWorldInAJar selftest: §7";
	
	private JarCommand() {}
	
	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(build("jar"));
		dispatcher.register(build("worldinajar"));
		dispatcher.register(build("wiaj"));
	}
	
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> build(String rootName) {
		return Commands.literal(rootName)
				.executes(JarCommand::usage)
				.then(Commands.literal("create")
						.executes(JarCommand::create))
				.then(Commands.literal("give")
						.executes(JarCommand::giveUsage)
						.then(Commands.argument("player", StringArgument.word())
								.suggests(SuggestionProviders.serverOnly((server, context, builder) ->
										SuggestionContext.suggest(
												server.getPlayerList().getPlayers().stream()
														.map(player -> player.getGameProfile().name())
														.toList(),
												builder
										)))
								.executes(JarCommand::give)))
				.then(Commands.literal("list")
						.executes(JarCommand::list))
				.then(Commands.literal("reload")
						.executes(JarCommand::reload))
				.then(Commands.literal("exit")
						.executes(JarCommand::exit))
				.then(Commands.literal("back")
						.executes(JarCommand::back)
						.then(Commands.argument("id", IntegerArgument.integer(0))
								.executes(JarCommand::backRetrieve)))
				.then(Commands.literal("admin")
						.executes(JarCommand::adminUsage)
						.then(Commands.literal("info")
								.executes(JarCommand::adminInfo))
						.then(Commands.literal("enter")
								.executes(JarCommand::adminEnterUsage)
								.then(Commands.argument("jar", StringArgument.greedyString())
										.suggests(SuggestionProviders.serverOnly((server, context, builder) ->
												SuggestionContext.suggest(
														loadedJars().stream()
																.map(jar -> String.valueOf(jar.getJarEntry().id()))
																.toList(),
														builder
												)))
										.executes(JarCommand::adminEnter)))
						.then(Commands.literal("exit")
								.executes(JarCommand::adminExit)))
				.then(Commands.literal("selftest")
						.executes(JarCommand::selftest))
				.then(Commands.argument("unknown", StringArgument.greedyString())
						.executes(JarCommand::usage));
	}
	
	private static int usage(CommandContext<CommandSourceStack> context) {
		send(context.getSource(), USAGE);
		return 1;
	}
	
	private static int create(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			send(context.getSource(), PLAYERS_ONLY);
			return 1;
		}
		if (!allowed(context.getSource(), "create", PermissionLevel.ALL)) {
			send(player, NO_PERMISSION);
			return 1;
		}
		if (!give(player, blankJar())) {
			send(player, INVENTORY_FULL);
			return 1;
		}
		
		send(player, CREATED_BLANK_JAR);
		return 1;
	}
	
	private static int giveUsage(CommandContext<CommandSourceStack> context) {
		if (!allowed(context.getSource(), "give", PermissionLevel.GAMEMASTERS)) {
			send(context.getSource(), NO_PERMISSION);
			return 1;
		}
		
		send(context.getSource(), USAGE_GIVE);
		return 1;
	}
	
	private static int give(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!allowed(source, "give", PermissionLevel.GAMEMASTERS)) {
			send(source, NO_PERMISSION);
			return 1;
		}
		
		String name = StringArgument.getString(context, "player");
		ServerPlayer target = source.getServer().getPlayerList().getPlayer(name);
		if (target == null) {
			send(source, PLAYER_NOT_ONLINE);
			return 1;
		}
		
		if (!give(target, blankJar())) {
			send(source, INVENTORY_FULL);
			return 1;
		}
		send(source, GAVE_JAR_PREFIX + target.getGameProfile().name() + GAVE_JAR_SUFFIX);
		return 1;
	}
	
	private static int list(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!allowed(source, "list", PermissionLevel.GAMEMASTERS)) {
			send(source, NO_PERMISSION);
			return 1;
		}
		
		List<WorldJarBlockEntity> jars = loadedJars();
		send(source, "§6World jars (" + jars.size() + "):");
		for (WorldJarBlockEntity jar : jars) {
			int id = jar.getJarEntry().id();
			int scale = jar.getScale();
			BlockPos pos = jar.getBlockPos();
			Level level = Objects.requireNonNull(jar.getLevel());
			String dimension = level.dimension().identifier().toString();
			String line = "§e" + id
					+ " §7owner=null state=placed outside=" + dimension + ":" + pos.getX() + "," + pos.getY() + "," + pos.getZ()
					+ " cell=" + id + " scale=" + scale
					+ " size=" + scale + "x" + scale + "x" + scale
					+ " parts=1 portal=none";
			send(source, line);
		}
		return 1;
	}
	
	private static int reload(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!allowed(source, "reload", PermissionLevel.GAMEMASTERS)) {
			send(source, NO_PERMISSION);
			return 1;
		}
		
		MinecraftServer server = source.getServer();
		server.reloadResources(server.getPackRepository().getSelectedIds());
		send(source, RELOADED);
		return 1;
	}
	
	private static int exit(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			send(context.getSource(), PLAYERS_ONLY);
			return 1;
		}
		if (!allowed(context.getSource(), "exit", PermissionLevel.ALL)) {
			send(player, NO_PERMISSION);
			return 1;
		}
		
		if (!player.level().dimension().equals(Dimensions.JAR)) {
			send(player, NOT_INSIDE_JAR);
			return 1;
		}
		if (!ServerPackets.exitJar(player)) {
			send(player, DOOR_CLOGGED);
		}
		return 1;
	}
	
	private static int back(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			send(context.getSource(), PLAYERS_ONLY);
			return 1;
		}
		if (!allowed(context.getSource(), "back", PermissionLevel.ALL)) {
			send(player, NO_PERMISSION);
			return 1;
		}
		
		List<WorldJarBlockEntity> jars = loadedJars().stream()
				.filter(jar -> player.getUUID().equals(jar.getLastHolder()))
				.sorted(Comparator.comparingInt(jar -> jar.getJarEntry().id()))
				.toList();
		if (jars.isEmpty()) {
			send(player, BACK_NONE);
			return 1;
		}
		
		int rows = Math.min(6, (jars.size() + 8) / 9);
		SimpleContainer container = new SimpleContainer(rows * 9);
		List<Integer> ids = new ArrayList<>();
		for (int i = 0; i < jars.size() && i < rows * 9; i++) {
			WorldJarBlockEntity jar = jars.get(i);
			container.setItem(i, displayItem(jar));
			ids.add(jar.getJarEntry().id());
		}
		
		player.openMenu(new SimpleMenuProvider(
				(containerId, inventory, ignored) -> new RecallMenu(containerId, inventory, container, rows, ids),
				Component.literal("Retrieve Your Jars")
		));
		return 1;
	}
	
	private static int backRetrieve(CommandContext<CommandSourceStack> context) {
		ServerPlayer player = context.getSource().getPlayer();
		if (player == null) {
			send(context.getSource(), PLAYERS_ONLY);
			return 1;
		}
		if (!allowed(context.getSource(), "back", PermissionLevel.ALL)) {
			send(player, NO_PERMISSION);
			return 1;
		}
		
		retrieve(player, IntegerArgument.getInteger(context, "id"));
		return 1;
	}
	
	private static int adminUsage(CommandContext<CommandSourceStack> context) {
		if (!allowed(context.getSource(), "admin", PermissionLevel.GAMEMASTERS)) {
			send(context.getSource(), NO_PERMISSION);
			return 1;
		}
		
		send(context.getSource(), ADMIN_USAGE);
		return 1;
	}
	
	private static int adminInfo(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!allowed(source, "admin", PermissionLevel.GAMEMASTERS)) {
			send(source, NO_PERMISSION);
			return 1;
		}
		
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			send(source, PLAYERS_ONLY);
			return 1;
		}
		
		WorldJarBlockEntity jar = enteredJar(player);
		if (jar == null) {
			send(player, NOT_INSIDE_JAR);
			return 1;
		}
		
		int id = jar.getJarEntry().id();
		int scale = jar.getScale();
		BlockPos pos = jar.getBlockPos();
		Level level = Objects.requireNonNull(jar.getLevel());
		String dimension = level.dimension().identifier().toString();
		String lastHolder = jar.getLastHolder() == null
				? "none"
				: playerName(source.getServer(), jar.getLastHolder());
		
		send(player, "§6Jar (unnamed)");
		send(player, "§7Id: §e" + id);
		send(player, "§7Owner: §enone");
		send(player, "§7Last holder: §e" + lastHolder);
		send(player, "§7State: §eplaced at " + dimension + " " + pos.getX() + "," + pos.getY() + "," + pos.getZ());
		send(player, "§7Size: §e" + scale + "x" + scale + "x" + scale + " §7scale: §e" + scale + " §7cell: §e" + id);
		send(player, "§7Respawn point: §enot set");
		send(player, "§7Occupants: §e" + occupants(source.getServer(), jar));
		return 1;
	}
	
	private static int adminEnterUsage(CommandContext<CommandSourceStack> context) {
		if (!allowed(context.getSource(), "admin", PermissionLevel.GAMEMASTERS)) {
			send(context.getSource(), NO_PERMISSION);
			return 1;
		}
		if (context.getSource().getPlayer() == null) {
			send(context.getSource(), PLAYERS_ONLY);
			return 1;
		}
		
		send(context.getSource(), USAGE_ADMIN_ENTER);
		return 1;
	}
	
	private static int adminEnter(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!allowed(source, "admin", PermissionLevel.GAMEMASTERS)) {
			send(source, NO_PERMISSION);
			return 1;
		}
		
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			send(source, PLAYERS_ONLY);
			return 1;
		}
		
		String query = StringArgument.getString(context, "jar").trim();
		int id;
		try {
			id = Integer.parseInt(query);
		} catch (NumberFormatException exception) {
			send(player, NO_JAR_MATCHES);
			return 1;
		}
		
		WorldJarBlockEntity jar = findJar(id);
		if (jar == null) {
			send(player, NO_JAR_MATCHES);
			return 1;
		}
		if (!ServerPackets.enterJar(player, jar)) {
			send(player, JAR_NOT_READY);
			return 1;
		}
		
		send(player, ENTERED_JAR_PREFIX + id + ENTERED_JAR_SUFFIX);
		return 1;
	}
	
	private static int adminExit(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!allowed(source, "admin", PermissionLevel.GAMEMASTERS)) {
			send(source, NO_PERMISSION);
			return 1;
		}
		
		ServerPlayer player = source.getPlayer();
		if (player == null) {
			send(source, PLAYERS_ONLY);
			return 1;
		}
		
		if (!player.level().dimension().equals(Dimensions.JAR)) {
			send(player, NOT_INSIDE_JAR);
			return 1;
		}
		if (!ServerPackets.exitJar(player)) {
			send(player, COULD_NOT_TELEPORT_OUT);
			return 1;
		}
		
		send(player, FORCED_OUT);
		return 1;
	}
	
	private static int selftest(CommandContext<CommandSourceStack> context) {
		if (!allowed(context.getSource(), "admin", PermissionLevel.GAMEMASTERS)) {
			send(context.getSource(), NO_PERMISSION);
			return 1;
		}
		
		MinecraftServer server = context.getSource().getServer();
		boolean dimension = server.getLevel(Dimensions.JAR) != null;
		boolean block = Blocks.WORLD_JAR.block() != null;
		boolean item = Blocks.WORLD_JAR.item() != null;
		int jars = loadedJars().size();
		send(context.getSource(), SELFTEST_STARTED
				+ "jar dimension=" + (dimension ? "ok" : "missing")
				+ " block=" + (block ? "ok" : "missing")
				+ " item=" + (item ? "ok" : "missing")
				+ " loaded jars=" + jars);
		return 1;
	}
	
	static void retrieve(ServerPlayer player, int id) {
		WorldJarBlockEntity jar = findJar(id);
		if (jar == null) {
			send(player, BACK_JAR_GONE);
			return;
		}
		if (!player.getUUID().equals(jar.getLastHolder())) {
			send(player, BACK_NOT_HOLDER);
			return;
		}
		
		if (!(jar.getLevel() instanceof ServerLevel level)) {
			send(player, BACK_JAR_GONE);
			return;
		}
		
		ItemStack stack = blankJar();
		stack.set(Components.JAR_ENTRY_TYPE, jar.getJarEntry());
		BlockPos pos = jar.getBlockPos();
		level.removeBlock(pos, false);
		give(player, stack);
		send(player, BACK_RETRIEVED);
	}
	
	private static WorldJarBlockEntity enteredJar(ServerPlayer player) {
		return ((PlayerWithEnteredJar) player).worldinajar$getJarLocation()
				.map(Networking.JarLocation::dimension)
				.map(dimension -> player.level().getServer().getLevel(dimension))
				.flatMap(level -> level == null
						? Optional.empty()
						: level.getBlockEntity(((PlayerWithEnteredJar) player).worldinajar$getJarLocation().orElseThrow().blockPos(), Blocks.WORLD_JAR.type()))
				.orElse(null);
	}
	
	private static List<WorldJarBlockEntity> loadedJars() {
		List<WorldJarBlockEntity> jars = new ArrayList<>();
		for (SoftReference<WorldJarBlockEntity> reference : new ArrayList<>(WorldJarBlockEntity.INSTANCES)) {
			WorldJarBlockEntity jar = reference.get();
			if (jar == null) continue;
			Level level = jar.getLevel();
			if (level == null || level.isClientSide() || level.dimension().equals(Dimensions.JAR)) continue;
			if (jar.getJarEntry().id() < 0) continue;
			jars.add(jar);
		}
		return jars;
	}
	
	private static WorldJarBlockEntity findJar(int id) {
		for (WorldJarBlockEntity jar : loadedJars()) {
			if (jar.getJarEntry().id() == id) return jar;
		}
		return null;
	}
	
	private static String occupants(MinecraftServer server, WorldJarBlockEntity jar) {
		Networking.JarLocation location = new Networking.JarLocation(jar.getBlockPos(), Objects.requireNonNull(jar.getLevel()).dimension());
		List<String> names = new ArrayList<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.level().dimension().equals(Dimensions.JAR)) continue;
			Optional<Networking.JarLocation> entered = ((PlayerWithEnteredJar) player).worldinajar$getJarLocation();
			if (entered.isPresent() && entered.get().equals(location)) {
				names.add(player.getGameProfile().name());
			}
		}
		names.sort(String::compareTo);
		return names.isEmpty() ? "none" : String.join(", ", names);
	}
	
	private static String playerName(MinecraftServer server, UUID uuid) {
		ServerPlayer player = server.getPlayerList().getPlayer(uuid);
		return player == null ? uuid.toString() : player.getGameProfile().name();
	}
	
	private static ItemStack displayItem(WorldJarBlockEntity jar) {
		ItemStack stack = new ItemStack(net.minecraft.world.item.Items.GLASS);
		int id = jar.getJarEntry().id();
		BlockPos pos = jar.getBlockPos();
		Level level = Objects.requireNonNull(jar.getLevel());
		stack.set(DataComponents.CUSTOM_NAME, Component.literal("World in a Jar"));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal("Id: " + id),
				Component.literal("Placed in " + level.dimension().identifier() + " at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ()),
				Component.literal("Click to retrieve into your inventory")
		)));
		return stack;
	}
	
	private static ItemStack blankJar() {
		return new ItemStack(Blocks.WORLD_JAR.item());
	}
	
	private static boolean give(ServerPlayer player, ItemStack stack) {
		boolean added = player.getInventory().add(stack);
		if (!stack.isEmpty()) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}
		return added;
	}
	
	private static boolean allowed(CommandSourceStack source, String node, PermissionLevel fallback) {
		return source.checkPermission(Identifier.fromNamespaceAndPath("worldinajar", node), fallback);
	}
	
	private static void send(CommandSourceStack source, String message) {
		source.sendSuccess(() -> LegacyText.legacy(message), false);
	}
	
	private static void send(ServerPlayer player, String message) {
		player.sendSystemMessage(LegacyText.legacy(message));
	}
}