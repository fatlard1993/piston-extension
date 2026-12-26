package justfatlard.piston_extension.quest;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import justfatlard.piston_extension.PistonExtensionData;
import justfatlard.village_quests.quest.VillagerQuest;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A piston that has to reach further than one block.
 *
 * <p>Right-clicking a piston cycles how far it pushes. There is no item, no
 * recipe and no particle to find: the block looks identical at every setting, so
 * the only way anyone learns this is being told, and nothing in the game tells
 * anyone anything about a block they have already used a hundred times.
 *
 * <p>The ask is a reach of three, because one is what a piston already does and
 * two could be an accident. Three is unmistakably somebody who knows.
 */
public class LongPistonQuest extends VillagerQuest {
	/** Cheap enough to run when a dialogue opens, wide enough to cover a work site. */
	private static final int SEARCH = 6;

	private static final int REQUIRED_REACH = 3;

	private final BlockPos near;

	public LongPistonQuest(String requesterName, UUID villagerUuid, BlockPos near) {
		super(VillagerQuest.QuestType.CREATION, requesterName, villagerUuid, 7);
		this.near = near.immutable();
	}

	@Override
	public String getDescription() {
		ThreadLocalRandom rng = ThreadLocalRandom.current();
		String[] lines = {
			this.requesterName + ": \"I want a gate that opens wide, and one block isn't enough. Would you build me a piston that pushes three blocks?\"",
			this.requesterName + ": \"I've heard that a piston can push three blocks, and I'd love to see it! Would you make one here for me?\"",
			this.requesterName + ": \"Would you set up a piston near me that pushes three blocks? You can change how far it goes with your hand.\""
		};
		return lines[rng.nextInt(lines.length)];
	}

	@Override
	public String getObjective() {
		return "build a piston within " + SEARCH + " blocks of " + this.requesterName + " and turn it on with a lever. Then right-click it with an empty hand until it says "
			+ REQUIRED_REACH + " blocks";
	}

	@Override
	public boolean checkCompletion(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel world)) return false;
		if (longPistonBy(world, this.near)) return true;

		Entity asker = world.getEntity(this.villagerUuid);
		return asker != null && longPistonBy(world, asker.blockPosition());
	}

	private static boolean longPistonBy(ServerLevel world, BlockPos middle) {
		PistonExtensionData data = PistonExtensionData.get(world);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int dx = -SEARCH; dx <= SEARCH; dx++) {
			for (int dy = -SEARCH; dy <= SEARCH; dy++) {
				for (int dz = -SEARCH; dz <= SEARCH; dz++) {
					cursor.set(middle.getX() + dx, middle.getY() + dy, middle.getZ() + dz);
					if (!world.isLoaded(cursor)) continue;

					BlockState state = world.getBlockState(cursor);
					if (!state.is(Blocks.PISTON) && !state.is(Blocks.STICKY_PISTON)) continue;

					if (data.getExtensionLength(cursor) >= REQUIRED_REACH) return true;
				}
			}
		}
		return false;
	}

	@Override
	public void onComplete(ServerPlayer player) {
		// The gate stays. It is the village's now, and it works.
	}
}
