package justfatlard.piston_extension.gametest;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.piston_extension.PistonExtensionData;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * A long reach pops what an ordinary piston pops: a torch and a shulker box in its way drop as
 * items, the box with everything still in it, and the stone behind them is pushed as if they were
 * not there.
 */
public final class PopsWhatPistonsPop implements FabricClientGameTest {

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

			server.runCommand("fill %d %d %d %d %d %d minecraft:smooth_stone".formatted(x - 2, y - 1, z - 3, x + 10, y - 1, z + 3));
			server.runCommand("setblock %d %d %d minecraft:piston[facing=east]".formatted(x, y, z));
			server.runCommand("setblock %d %d %d minecraft:torch".formatted(x + 1, y, z));
			server.runCommand("setblock %d %d %d minecraft:shulker_box{Items:[{Slot:0b,id:\"minecraft:diamond\",count:5}]}".formatted(x + 2, y, z));
			server.runCommand("setblock %d %d %d minecraft:stone".formatted(x + 3, y, z));
			server.runOnServer(s -> PistonExtensionData.get(s.overworld()).setExtensionLength(new BlockPos(x, y, z), 3));
			server.runCommand("setblock %d %d %d minecraft:redstone_block".formatted(x - 1, y, z));
			context.waitTicks(10);

			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				check(level.getBlockState(new BlockPos(x + 3, y, z)).is(Blocks.PISTON_HEAD), "the piston did not reach three");
				check(level.getBlockState(new BlockPos(x + 4, y, z)).is(Blocks.STONE), "one past the head is " + level.getBlockState(new BlockPos(x + 4, y, z)) + ", not the stone");
				check(level.getBlockState(new BlockPos(x + 5, y, z)).isAir(), "two past the head is " + level.getBlockState(new BlockPos(x + 5, y, z)) + ", which should have popped");
				AABB around = new AABB(new BlockPos(x + 3, y, z)).inflate(10);
				int torches = 0;
				int diamonds = 0;
				for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, around)) {
					ItemStack stack = item.getItem();
					if (stack.is(Items.TORCH)) torches += stack.getCount();
					if (stack.is(Items.SHULKER_BOX)) {
						diamonds += stack.get(DataComponents.CONTAINER).nonEmptyItemCopyStream()
							.filter(held -> held.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
					}
				}
				check(torches == 1, torches + " torches dropped, not the one that stood there");
				check(diamonds == 5, "the dropped shulker box holds " + diamonds + " of its five diamonds");
			});
		}
	}

	private static void check(boolean ok, String complaint) {
		if (!ok) throw new AssertionError(complaint);
	}
}
