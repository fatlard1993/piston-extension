package justfatlard.piston_extension.gametest;

import java.util.Random;

import justfatlard.pandorical.gametest.Smoke;
import justfatlard.piston_extension.PistonExtensionData;
import justfatlard.piston_extension.integration.PistonLesson;
import justfatlard.village_quests.quest.LessonProgress;
import justfatlard.village_quests.quest.LessonQuest;
import justfatlard.village_quests.quest.VillagerQuest;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;

/** A mason offers one lesson, done by a piston near the player set to three and not to two, and not offered again. */
public final class MasonShowsReach implements FabricClientGameTest {
	private static final Random ALWAYS = new Random() {
		@Override
		public float nextFloat() {
			return 0F;
		}
	};

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, "piston-extension", session -> session.onServer(server -> {
			ServerLevel level = server.overworld();
			ServerPlayer player = session.player();
			Villager mason = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
			check(offer(mason, level, player, 10) == null, "a mason taught somebody the village hardly knows");
			VillagerQuest lesson = offer(mason, level, player, 20);
			check(lesson != null, "a mason offered no lesson");
			BlockPos at = player.blockPosition().offset(3, 1, 0);
			level.setBlockAndUpdate(at, Blocks.STICKY_PISTON.defaultBlockState());
			check(!lesson.checkCompletion(player), "a piston as it comes finished the lesson");
			PistonExtensionData.get(level).setExtensionLength(at, 2);
			check(!lesson.checkCompletion(player), "a piston set to two finished the lesson");
			PistonExtensionData.get(level).setExtensionLength(at, 3);
			check(lesson.checkCompletion(player), "a piston set to three did not finish the lesson");
			lesson.onComplete(player);
			check(level.getBlockState(at).is(Blocks.STICKY_PISTON), "the mason took the piston");
			check(LessonProgress.knowsCraft(level, player.getUUID(), PistonLesson.KEY), "one lesson was not the whole of it");
			check(offer(mason, level, player, 100) == null, "the lesson was offered twice");
		}));
	}

	private static VillagerQuest offer(Villager mason, ServerLevel level, ServerPlayer player, int reputation) {
		return LessonQuest.tryCreate(mason, "Mort", PistonLesson.PROFESSION, level, player.getUUID(), reputation, ALWAYS);
	}

	private static void check(boolean held, String otherwise) {
		if (!held) throw new AssertionError(otherwise);
	}
}
