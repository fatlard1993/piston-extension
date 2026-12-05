# Piston Extension - Development Guide

For what the mod is and how it plays, see [README.md](README.md).

## Installation

Install server-side alongside its declared dependencies (see `fabric.mod.json`); connecting clients need only Pandorical. Version targets live in `gradle.properties` (Minecraft, loader, Fabric API) and `fabric.mod.json` (Java).

## Where the reach lives

Each piston's length is kept in `PistonExtensionData`, a `SavedData` keyed by block position; only lengths above 1 are stored. A long reach is not a vanilla piston move: for a length above 1, `PistonBaseBlockMixin` cancels the vanilla extend and `PistonExtension.placeExtension` sets the shafts, head and pushed blocks down in one step, then shoves entities clear itself.
