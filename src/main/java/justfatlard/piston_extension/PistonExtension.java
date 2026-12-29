package justfatlard.piston_extension;

import java.util.ArrayList;
import java.util.List;

import justfatlard.pandorical.api.BlockRegistration;
import justfatlard.pandorical.api.PandoricalApi;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.PistonType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class PistonExtension implements ModInitializer {
	public static final String MOD_ID = "piston-extension";
	public static Block PISTON_SHAFT;

	@Override
	public void onInitialize() {
      // Guarded class load: the tip registration names block-tip types.
      if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("block-tip")) {
         justfatlard.piston_extension.integration.PistonTipRegistration.register();
      }

		// Guarded class load: PistonLesson names village-quests types.
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("village-quests-justfatlard")) {
			justfatlard.piston_extension.integration.PistonLesson.register();
		}

		if (PandoricalApi.isAvailable()) {
			PandoricalApi.content().registerBlock(MOD_ID + ":piston_shaft", new BlockRegistration()
					.baseBlock("minecraft:piston_head")
					.property("facing")
					.model(MOD_ID + ":block/piston_shaft"));
			PandoricalApi.content().registerModAssets(MOD_ID);
		}

		ResourceKey<Block> shaftKey = ResourceKey.create(Registries.BLOCK,
				Identifier.fromNamespaceAndPath(MOD_ID, "piston_shaft"));
		PISTON_SHAFT = Registry.register(BuiltInRegistries.BLOCK, shaftKey,
				new PistonShaftBlock(Block.Properties.of()
						.setId(shaftKey)
						.strength(1.5f)
						.noOcclusion()
						.pushReaction(PushReaction.IMMOVEABLE)));
		UseBlockCallback.EVENT.register(this::onUseBlock);
	}

	public static void removeExtension(Level level, BlockPos pistonPos, Direction facing) {
		for (int i = 1; i <= 3; i++) {
			BlockPos extPos = offsetPos(pistonPos, facing, i);
			Block block = level.getBlockState(extPos).getBlock();
			if (block instanceof PistonHeadBlock || block == PISTON_SHAFT) {
				level.removeBlock(extPos, true);
			} else {
				break;
			}
		}
	}

	/**
	 * Extends a piston that has nothing out yet {@code length} blocks, pushing what is in the way.
	 *
	 * @return false, with the world untouched, when the push cannot happen
	 */
	public static boolean placeExtension(ServerLevel level, BlockPos pistonPos,
			Direction facing, int length, boolean sticky) {
		Push push = planExtension(level, pistonPos, facing, length, 0);
		if (push == null) return false;
		applyExtension(level, pistonPos, facing, length, sticky, push);
		return true;
	}

	/**
	 * The blocks a push moves, in order out from the piston: the first lands just past the head
	 * and each after it one further, so the last lands {@code filled} out. Those in {@code popped}
	 * break where they stand and drop, as a piston breaks a torch or a shulker box.
	 */
	public record Push(List<BlockState> moved, List<BlockPos> popped, int filled) {}

	/**
	 * What extending {@code length} out would move, worked out before a single block is touched,
	 * or null when it cannot be done: something unmovable in the way, more than a vanilla piston
	 * moves at once, or anything having to go past the edge of the world or into an unloaded
	 * chunk. Deciding all of it first is the point. Removing each block as it was checked lost
	 * every block before the one that refused.
	 *
	 * <p>Each block in the way is shoved just ahead of whatever is already in front of the piston,
	 * the head or the block shoved before it, so blocks with gaps between them close up and the
	 * shove goes on until it reaches a gap it does not need.
	 *
	 * @param owned how many blocks out are this piston's own head and shafts, about to be taken
	 *     down, and so free to stand in
	 */
	public static Push planExtension(ServerLevel level, BlockPos pistonPos, Direction facing,
			int length, int owned) {
		for (int i = 1; i <= length; i++) {
			if (!canTake(level, offsetPos(pistonPos, facing, i))) return null;
		}

		List<BlockState> moved = new ArrayList<>();
		List<BlockPos> popped = new ArrayList<>();
		int front = length;
		// Every position looked at here is one canTake has already passed: up to the head in the
		// loop above, past it as the landing spot of an earlier block.
		for (int i = owned + 1; i <= front; i++) {
			BlockPos p = offsetPos(pistonPos, facing, i);
			BlockState s = level.getBlockState(p);
			if (s.isAir() || s.canBeReplaced()) continue;
			if (!PistonBaseBlock.isPushable(s, level, p, facing, true, facing)) return null;
			// Pushable, the game says of these too: it means a piston may go through them.
			if (s.getPistonPushReaction() == PushReaction.POPPED) {
				popped.add(p);
				continue;
			}
			if (moved.size() >= PistonStructureResolver.MAX_PUSH_DEPTH) return null;
			if (!canTake(level, offsetPos(pistonPos, facing, front + 1))) return null;
			moved.add(s);
			front++;
		}
		return new Push(moved, popped, front);
	}

	/** A spot a head, a shaft or a pushed block can be set down in without loading anything. */
	private static boolean canTake(ServerLevel level, BlockPos pos) {
		return level.isInsideBuildHeight(pos)
				&& level.getWorldBorder().isWithinBounds(pos)
				&& level.hasChunkAt(pos);
	}

	/** Carries out a push {@link #planExtension} found possible, with nothing changed since. */
	public static void applyExtension(ServerLevel level, BlockPos pistonPos, Direction facing,
			int length, boolean sticky, Push push) {
		for (BlockPos pos : push.popped()) {
			// A bed's or a tall flower's other half goes with the first.
			if (level.getBlockState(pos).getPistonPushReaction() == PushReaction.POPPED) level.destroyBlock(pos, true);
		}

		// Farthest first, so each block lands on a spot whose own block has already gone on ahead.
		// Every pushed block's old spot is either the landing spot of another or under the head.
		List<BlockState> moved = push.moved();
		for (int i = moved.size() - 1; i >= 0; i--) {
			level.setBlock(offsetPos(pistonPos, facing, length + 1 + i), moved.get(i), Block.UPDATE_ALL);
		}

		PistonType type = sticky ? PistonType.STICKY : PistonType.DEFAULT;
		for (int i = 1; i <= length; i++) {
			BlockPos extPos = offsetPos(pistonPos, facing, i);
			if (i < length) {
				level.setBlock(extPos, PISTON_SHAFT.defaultBlockState()
						.setValue(DirectionalBlock.FACING, facing), Block.UPDATE_ALL);
			} else {
				level.setBlock(extPos, Blocks.PISTON_HEAD.defaultBlockState()
						.setValue(PistonHeadBlock.FACING, facing)
						.setValue(PistonHeadBlock.SHORT, false)
						.setValue(PistonHeadBlock.TYPE, type), Block.UPDATE_ALL);
			}
		}

		shove(level, pistonPos, facing, push.filled());
	}

	/** How many blocks out from the piston are its own head and shafts, as removeExtension sees them. */
	static int extensionSpan(Level level, BlockPos pistonPos, Direction facing) {
		int span = 0;
		for (int i = 1; i <= 3; i++) {
			Block block = level.getBlockState(offsetPos(pistonPos, facing, i)).getBlock();
			if (!(block instanceof PistonHeadBlock) && block != PISTON_SHAFT) break;
			span = i;
		}
		return span;
	}

	/**
	 * Everything in the way shoved out ahead of the blocks now standing in front of the piston,
	 * as a vanilla piston shoves it. The blocks here are set down at once rather than moved, so
	 * the game never pushes anything for them: without this a mob or a player is simply left
	 * inside the head, and a dropped item sits in it.
	 *
	 * <p>What cannot be shoved clear, because something solid stands ahead of it, stays where it
	 * is, pinned: a mob suffocates as it would against a wall, and an item, where xp-crush is
	 * installed, is crushed.
	 *
	 * @param filled how many blocks out from the piston are now taken, its head, its shafts and
	 *     every block it pushed
	 */
	static void shove(ServerLevel level, BlockPos pistonPos, Direction facing, int filled) {
		AABB taken = new AABB(offsetPos(pistonPos, facing, 1)).minmax(new AABB(offsetPos(pistonPos, facing, filled)));
		BlockPos front = offsetPos(pistonPos, facing, filled);
		for (Entity entity : level.getEntities((Entity) null, taken, entity -> !entity.isSpectator() && entity.getPistonPushReaction() != PushReaction.IGNORE_ENTITY)) {
			AABB box = entity.getBoundingBox();
			// From the edge of the entity nearest the piston to the face of the front block.
			double gap = switch (facing.getAxisDirection()) {
				case POSITIVE -> front.get(facing.getAxis()) + 1 - box.min(facing.getAxis());
				case NEGATIVE -> box.max(facing.getAxis()) - front.get(facing.getAxis());
			};
			if (gap <= 0) continue;
			double step = gap + 0.01;
			Vec3 move = new Vec3(facing.getStepX() * step, facing.getStepY() * step, facing.getStepZ() * step);
			if (level.noCollision(entity, box.move(move))) {
				entity.setPos(entity.position().add(move));
				entity.needsSync = true;
			} else if (entity instanceof ItemEntity item
					&& net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("xp-crush")) {
				justfatlard.piston_extension.integration.CrushIntegration.pinned(level, item, filled);
			}
		}
	}

	/**
	 * The extended long piston a shaft or head at {@code pos} belongs to, walking back along its
	 * shafts, or null when there is none.
	 */
	public static BlockPos findBase(LevelReader level, BlockPos pos, Direction facing) {
		BlockPos p = pos.relative(facing.getOpposite());
		for (int i = 0; i < 3; i++) {
			BlockState s = level.getBlockState(p);
			if (s.getBlock() instanceof PistonBaseBlock
					&& s.getValue(PistonBaseBlock.EXTENDED)
					&& s.getValue(DirectionalBlock.FACING) == facing) {
				return p;
			}
			if (s.getBlock() != PISTON_SHAFT || s.getValue(DirectionalBlock.FACING) != facing) {
				return null;
			}
			p = p.relative(facing.getOpposite());
		}
		return null;
	}

	/**
	 * A player about to break a shaft or head: in creative, the base goes with it and drops
	 * nothing, as vanilla does for the head of a short piston.
	 */
	public static void playerBreaksPart(Level level, BlockPos pos, Direction facing, Player player) {
		if (level.isClientSide() || !player.preventsBlockDrops()) return;
		BlockPos base = findBase(level, pos, facing);
		if (base != null) level.destroyBlock(base, false);
	}

	/** A shaft or head gone, not by the piston's own hand: the base breaks too, and drops. */
	public static void partRemoved(ServerLevel level, BlockPos pos, Direction facing) {
		BlockPos base = findBase(level, pos, facing);
		if (base != null) level.destroyBlock(base, true);
	}

	public static BlockPos offsetPos(BlockPos pos, Direction dir, int distance) {
		return pos.offset(
				dir.getStepX() * distance,
				dir.getStepY() * distance,
				dir.getStepZ() * distance);
	}

	private InteractionResult onUseBlock(Player player, Level level,
			InteractionHand hand, BlockHitResult hitResult) {

		if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;

		BlockPos pos = hitResult.getBlockPos();
		BlockState state = level.getBlockState(pos);

		if (!(state.getBlock() instanceof PistonBaseBlock)) return InteractionResult.PASS;
		if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
		if (!state.getValue(PistonBaseBlock.EXTENDED)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.PASS;

		PistonExtensionData data = PistonExtensionData.get(serverLevel);
		int currentLength = data.getExtensionLength(pos);
		Direction facing = state.getValue(DirectionalBlock.FACING);
		boolean sticky = state.getBlock() == Blocks.STICKY_PISTON;
		int owned = extensionSpan(level, pos, facing);

		// The next length round the cycle that can actually be reached, every one of them checked
		// before the piston's head comes off: one that cannot be reached is passed over rather than
		// leaving the piston extended with nothing out, and passing over a long reach comes round
		// to one, which a piston already pushing always has room for.
		int newLength = currentLength;
		Push push = null;
		List<Integer> blocked = new ArrayList<>();
		for (int step = 1; step <= 3; step++) {
			int candidate = ((currentLength - 1 + step) % 3) + 1;
			push = planExtension(serverLevel, pos, facing, candidate, owned);
			if (push != null) {
				newLength = candidate;
				break;
			}
			if (candidate != currentLength) blocked.add(candidate);
		}

		if (push == null || newLength == currentLength) {
			player.sendOverlayMessage(Component.literal("Piston extension: " + currentLength + " block"
					+ (currentLength > 1 ? "s" : "") + blockedNote(blocked)));
			return InteractionResult.SUCCESS;
		}

		removeExtension(level, pos, facing);
		data.setExtensionLength(pos, newLength);
		applyExtension(serverLevel, pos, facing, newLength, sticky, push);

		if (sticky && newLength < currentLength) {
			BlockPos oldStuckPos = offsetPos(pos, facing, currentLength + 1);
			BlockPos newStuckPos = offsetPos(pos, facing, newLength + 1);
			BlockState stuckState = serverLevel.getBlockState(oldStuckPos);
			if (!stuckState.isAir() && !stuckState.canBeReplaced()
					&& PistonBaseBlock.isPushable(stuckState, serverLevel, oldStuckPos,
							facing.getOpposite(), false, facing)
					&& serverLevel.getBlockState(newStuckPos).isAir()) {
				serverLevel.setBlock(newStuckPos, stuckState, Block.UPDATE_ALL);
				serverLevel.removeBlock(oldStuckPos, false);
			}
		}

		player.sendOverlayMessage(
				Component.literal("Piston extension: " + newLength + " block"
						+ (newLength > 1 ? "s" : "") + blockedNote(blocked)));

		return InteractionResult.SUCCESS;
	}

	/** " (3 is blocked)", " (2 and 3 are blocked)", or nothing when every length was in reach. */
	private static String blockedNote(List<Integer> blocked) {
		if (blocked.isEmpty()) return "";
		List<Integer> sorted = blocked.stream().sorted().toList();
		String which = String.join(" and ", sorted.stream().map(String::valueOf).toList());
		return " (" + which + (sorted.size() > 1 ? " are" : " is") + " blocked)";
	}
}
