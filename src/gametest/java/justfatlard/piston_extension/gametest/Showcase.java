package justfatlard.piston_extension.gametest;

import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.piston_extension.PistonExtensionData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The picture for the readme and the mod page: three pistons side by side, set to reach one, two
 * and three blocks, each holding a block up at the end of its reach on the shafts between.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261218L;
	private static final String[] LOAD = {"minecraft:gold_block", "minecraft:emerald_block", "minecraft:diamond_block"};

	@Override
	public void runTest(ClientGameTestContext context) {
		// Only a picture comes of this, so without -Ppictures its world is not built at all.
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, SEED)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			server.waitFor(s -> PandoricalApi.isContentReady(connection.getServerPlayer()));
			Pictures.stage(context, server, Pictures.MORNING);

			BlockPos at = server.computeOnServer(s -> {
				BlockPos spawn = connection.getServerPlayer().blockPosition();
				BlockPos ground = Pictures.dryGround(s.overworld(), spawn.getX(), spawn.getZ(), 24);
				if (ground != null) Pictures.clearAround(s.overworld(), ground, 9, 10);
				return ground;
			});
			if (at == null) throw new AssertionError("no dry ground near spawn");
			int x = at.getX(), y = at.getY(), z = at.getZ();

			fill(server, x - 5, y - 1, z - 3, x + 5, y - 1, z + 8, "minecraft:smooth_stone");
			fill(server, x - 5, y, z - 3, x + 5, y + 6, z + 8, "minecraft:air");
			for (int i = 0; i < 3; i++) {
				int px = x + (i - 1) * 3;
				int reach = i + 1;
				server.runCommand("setblock %d %d %d minecraft:sticky_piston[facing=up]".formatted(px, y, z));
				server.runCommand("setblock %d %d %d %s".formatted(px, y + 1, z, LOAD[i]));
				server.runOnServer(s -> PistonExtensionData.get(s.overworld()).setExtensionLength(new BlockPos(px, y, z), reach));
			}
			context.waitTicks(5);
			for (int i = 0; i < 3; i++) {
				server.runCommand("setblock %d %d %d minecraft:redstone_block".formatted(x + (i - 1) * 3, y, z - 1));
			}
			context.waitTicks(20);
			for (int i = 0; i < 3; i++) {
				int px = x + (i - 1) * 3, top = y + i + 2;
				String load = LOAD[i];
				boolean up = server.computeOnServer(s -> net.minecraft.core.registries.BuiltInRegistries.BLOCK
					.getKey(s.overworld().getBlockState(new BlockPos(px, top, z)).getBlock()).toString().equals(load));
				if (!up) throw new AssertionError("the piston set to " + (i + 1) + " did not lift its block to y " + top);
			}

			Vec3 target = new Vec3(x + 0.5, y + 2.2, z + 0.5);
			Pictures.look(server, new Vec3(x + 2.5, y + 1.2, z + 8.5), target);
			Pictures.shoot(context, connection, "piston-reaches");
		}
	}

	private static void fill(TestServerContext server, int x1, int y1, int z1, int x2, int y2, int z2, String block) {
		server.runCommand("fill %d %d %d %d %d %d %s".formatted(x1, y1, z1, x2, y2, z2, block));
	}
}
