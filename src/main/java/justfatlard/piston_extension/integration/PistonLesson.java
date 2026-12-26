package justfatlard.piston_extension.integration;

import java.util.List;
import java.util.function.Predicate;

import justfatlard.piston_extension.PistonExtensionData;
import justfatlard.village_quests.api.LessonApi;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A mason showing somebody that a piston can be set to push further: one lesson, since nothing
 * about the block says so and there is only the one thing to know.
 *
 * <p>Names Village Quests types directly, so it is only loaded behind the check for that mod.
 */
public final class PistonLesson {
	private PistonLesson() {}

	public static final String KEY = "piston-extension:reach";
	public static final String PROFESSION = "mason";

	private static final int LOOKS = 6;
	/** One is what every piston does, and two could be a stray click. */
	private static final int REACH = 3;
	private static final int KNOWN_TO_THE_VILLAGE = 15;

	/** A piston set to push three blocks near the player. No stack is it. */
	public record Shown() implements Predicate<ItemStack> {
		@Override
		public boolean test(ItemStack stack) {
			return false;
		}

		public boolean near(ServerPlayer player) {
			if (!(player.level() instanceof ServerLevel level)) return false;
			PistonExtensionData lengths = PistonExtensionData.get(level);
			BlockPos at = player.blockPosition();
			for (BlockPos pos : BlockPos.betweenClosed(at.offset(-LOOKS, -LOOKS, -LOOKS), at.offset(LOOKS, LOOKS, LOOKS))) {
				if (!level.hasChunkAt(pos)) continue;
				BlockState state = level.getBlockState(pos);
				if ((state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON)) && lengths.getExtensionLength(pos) >= REACH) return true;
			}
			return false;
		}
	}

	public static void register() {
		LessonApi.Policy usual = LessonApi.Policy.standard();
		LessonApi.register(new LessonApi.Craft(
			KEY,
			PROFESSION,
			new LessonApi.Policy(KNOWN_TO_THE_VILLAGE, usual.startChance(), usual.resumeChance(), usual.reminderChance(),
				usual.recognitionChance(), usual.ticksBetweenLessons()),
			List.of(new LessonApi.Lesson(
				"Did you know a piston can push further than one block? Let me show you. Put a piston down near me and switch it "
					+ "on with a lever. Then right-click it with an empty hand until it says 3 blocks.",
				"put a piston near {name} and switch it on with a lever, then right-click it with an empty hand until it says "
					+ REACH + " blocks",
				"Well done! It pushes 3 blocks now.",
				"You can set any piston to push 1, 2 or 3 blocks. It stays how you leave it, so you only have to do it once.",
				"A sticky piston pulls the block all the way back, too, so two rows of them make a wide door.",
				Items.PISTON, new Shown(), 7)),
			LessonApi.Openings.silent(),
			new LessonApi.Hooks() {
				/** The piston is the player's, to take or leave there. */
				@Override
				public boolean takesTheWork() {
					return false;
				}

				@Override
				public boolean holdsElsewhere(ServerPlayer player, Predicate<ItemStack> wanted) {
					return wanted instanceof Shown shown && shown.near(player);
				}
			}));
	}
}
