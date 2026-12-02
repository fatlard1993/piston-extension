package justfatlard.piston_extension.gametest;

import justfatlard.piston_extension.PistonExtensionData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;

/**
 * A piston pushing three, broken by a player at its head or at a shaft, goes all at once, as a
 * vanilla piston does when its head is broken: in creative nothing drops, in survival the piston
 * itself does.
 */
public final class BreaksWhole implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getConnection().waitForChunksRender();
			BlockPos origin = server.computeOnServer(s -> world.getConnection().getServerPlayer().blockPosition());
			int x = origin.getX() + 10;
			int y = 120;
			int z = origin.getZ();

			breakAt(context, world, server, x, y, z, 3, GameType.CREATIVE, "the head in creative");
			breakAt(context, world, server, x, y, z + 3, 2, GameType.CREATIVE, "a shaft in creative");
			breakAt(context, world, server, x, y, z + 6, 3, GameType.SURVIVAL, "the head in survival");
			breakAt(context, world, server, x, y, z + 9, 1, GameType.SURVIVAL, "a shaft in survival");
		}
	}

	/** A piston facing east, extended three, broken {@code out} blocks in front of it. */
	private static void breakAt(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server,
			int x, int y, int z, int out, GameType mode, String what) {
		server.runCommand("fill %d %d %d %d %d %d minecraft:smooth_stone".formatted(x - 2, y - 1, z - 1, x + 5, y - 1, z + 1));
		server.runCommand("fill %d %d %d %d %d %d minecraft:air".formatted(x - 2, y, z - 1, x + 5, y + 2, z + 1));
		server.runCommand("setblock %d %d %d minecraft:piston[facing=east]".formatted(x, y, z));
		server.runOnServer(s -> PistonExtensionData.get(s.overworld()).setExtensionLength(new BlockPos(x, y, z), 3));
		server.runCommand("setblock %d %d %d minecraft:redstone_block".formatted(x - 1, y, z));
		context.waitTicks(10);

		server.runOnServer(s -> {
			var player = world.getConnection().getServerPlayer();
			player.setGameMode(mode);
			check(s.overworld().getBlockState(new BlockPos(x + 3, y, z)).is(net.minecraft.world.level.block.Blocks.PISTON_HEAD),
					"the piston never reached three out, so " + what + " proves nothing");
			player.gameMode.destroyBlock(new BlockPos(x + out, y, z));
		});
		context.waitTicks(5);

		server.runOnServer(s -> {
			var level = s.overworld();
			for (int i = 0; i <= 3; i++) {
				check(level.getBlockState(new BlockPos(x + i, y, z)).isAir(),
						"breaking " + what + " left " + level.getBlockState(new BlockPos(x + i, y, z)) + " " + i + " out");
			}
			boolean dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(x, y, z)).inflate(4))
					.stream().anyMatch(item -> item.getItem().is(Items.PISTON));
			check(dropped == (mode == GameType.SURVIVAL),
					"breaking " + what + (dropped ? " dropped the piston" : " did not drop the piston"));
			level.getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(x, y, z)).inflate(4)).forEach(ItemEntity::discard);
		});
	}

	private static void check(boolean ok, String complaint) {
		if (!ok) throw new AssertionError(complaint);
	}
}
