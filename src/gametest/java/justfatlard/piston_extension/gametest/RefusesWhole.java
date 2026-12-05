package justfatlard.piston_extension.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.piston_extension.PistonExtensionData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;

/**
 * A long reach that cannot be made changes nothing. Powered against blocks it cannot move, the
 * piston stays in and every block stays where it was; it used to take each block out as it checked
 * it, so stone in front vanished when obsidian further on refused, and stone with a gap in it was
 * shoved over the top of obsidian it never checked.
 */
public final class RefusesWhole implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Smoke.full()) return;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			world.getConnection().waitForChunksRender();
			BlockPos origin = server.computeOnServer(s -> world.getConnection().getServerPlayer().blockPosition());
			int x = origin.getX() + 10;
			int y = 120;
			int z = origin.getZ();

			// Stone in front, obsidian where the stone would have to go.
			build(server, x, y, z);
			server.runCommand("setblock %d %d %d minecraft:stone".formatted(x + 1, y, z));
			server.runCommand("setblock %d %d %d minecraft:obsidian".formatted(x + 4, y, z));
			power(context, server, x, y, z);
			expect(server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				return first(
						retracted(level, x, y, z),
						at(level, x + 1, y, z, Blocks.STONE, "the stone in front of a push that could not happen"),
						at(level, x + 2, y, z, Blocks.AIR, "two out"),
						at(level, x + 3, y, z, Blocks.AIR, "three out"),
						at(level, x + 4, y, z, Blocks.OBSIDIAN, "the obsidian"));
			}));

			// Stone, a gap, stone: the two close up and need two spots past the head, the second
			// of them obsidian.
			int z2 = z + 3;
			build(server, x, y, z2);
			server.runCommand("setblock %d %d %d minecraft:stone".formatted(x + 1, y, z2));
			server.runCommand("setblock %d %d %d minecraft:stone".formatted(x + 3, y, z2));
			server.runCommand("setblock %d %d %d minecraft:obsidian".formatted(x + 5, y, z2));
			power(context, server, x, y, z2);
			expect(server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				return first(
						retracted(level, x, y, z2),
						at(level, x + 1, y, z2, Blocks.STONE, "the near stone"),
						at(level, x + 3, y, z2, Blocks.STONE, "the far stone"),
						at(level, x + 5, y, z2, Blocks.OBSIDIAN, "the obsidian past both stones"));
			}));
		}
	}

	/** A floor, room, and a piston facing east at x set to push three, not yet powered. */
	private static void build(TestServerContext server, int x, int y, int z) {
		server.runCommand("fill %d %d %d %d %d %d minecraft:smooth_stone".formatted(x - 2, y - 1, z - 1, x + 8, y - 1, z + 1));
		server.runCommand("fill %d %d %d %d %d %d minecraft:air".formatted(x - 2, y, z - 1, x + 8, y + 2, z + 1));
		server.runCommand("setblock %d %d %d minecraft:piston[facing=east]".formatted(x, y, z));
		server.runOnServer(s -> PistonExtensionData.get(s.overworld()).setExtensionLength(new BlockPos(x, y, z), 3));
	}

	private static void power(ClientGameTestContext context, TestServerContext server, int x, int y, int z) {
		server.runCommand("setblock %d %d %d minecraft:redstone_block".formatted(x - 1, y, z));
		context.waitTicks(10);
	}

	/** A powered piston that refused: still in, with nothing standing in front of it of its own. */
	private static String retracted(ServerLevel level, int x, int y, int z) {
		var state = level.getBlockState(new BlockPos(x, y, z));
		if (!(state.getBlock() instanceof PistonBaseBlock)) return "the piston itself is gone: " + state;
		if (state.getValue(PistonBaseBlock.EXTENDED)) return "the piston extended into blocks it cannot move";
		return "";
	}

	private static String at(ServerLevel level, int x, int y, int z, Block block, String what) {
		var state = level.getBlockState(new BlockPos(x, y, z));
		return state.is(block) ? "" : what + " is " + state + ", not " + block;
	}

	/** The first complaint, or "" when there is none: computeOnServer hands a value back, so OK is "" rather than null. */
	private static String first(String... complaints) {
		for (String complaint : complaints) if (!complaint.isEmpty()) return complaint;
		return "";
	}

	private static void expect(String complaint) {
		if (!complaint.isEmpty()) throw new AssertionError(complaint);
	}
}
