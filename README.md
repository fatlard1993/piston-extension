# Piston Extension

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/piston-extension"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

A piston that reaches one, two or three blocks, set by hand.

![Three sticky pistons side by side, powered, holding a gold, an emerald and a diamond block up at one, two and three blocks, the longer two on piston shafts](screenshots/piston-reaches.jpg)

## What it does

- **Right-click a powered, extended piston with an empty hand** to cycle its extension length between 1, 2, and 3 blocks (a message above the hotbar confirms the new length). A length with something in its way that won't move is skipped, and the message names it as blocked
- Works on both regular and sticky pistons: sticky pistons pull the block back when retracting, and re-adjusting length while extended repositions any stuck block accordingly
- A **Piston Shaft** fills the gap between the piston and its head when it reaches more than 1 block; nothing can push it, and it goes when the piston retracts
- Breaking the head or a shaft of a long piston breaks the whole piston, as breaking a vanilla piston's head does
- Each piston keeps its length through world reloads
- Shoves whatever is in the way out ahead of the head, as a vanilla piston does; anything with something solid ahead of it stays pinned, and with [xp-crush](https://github.com/fatlard1993/xp-crush) installed a pinned item is crushed for experience
- A push that would fail on a vanilla piston (unmovable blocks, too many blocks in the chain) still fails here

## Learning it

Right-clicking a piston cycles how far it pushes, and there is nothing to find: no recipe, no item, no particle. The block looks identical at every setting, so the only way anyone learns this is being told.

With [village-quests](https://github.com/fatlard1993/village-quests) installed, a mason or toolsmith wants a gate that actually opens and asks you to set a piston to a reach of three. One is what a piston already does and two could be an accident; three is unmistakably somebody who knows.

With [block-tip](https://github.com/fatlard1993/block-tip) installed, looking at a piston set to 2 or 3 shows "Pushes 2" or "Pushes 3". A piston at 1 shows nothing, since that is what every piston does.

## For server owners

### Pandorical

Piston Extension goes on the server only, with [Fabric API](https://modrinth.com/mod/fabric-api), and **[Pandorical](https://github.com/fatlard1993/pandorical) is required there and on every player's client**: the Piston Shaft is a new block, and a client without Pandorical has no entry for it.

### Development

Installing is in [DEVELOPMENT.md](DEVELOPMENT.md).

### License

MIT, see [LICENSE](LICENSE).
