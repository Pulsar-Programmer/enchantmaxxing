# Minecraft version branches

- Keep `main` on the latest Minecraft version supported by Final Tinted Touch. Develop and test the next version on an update branch, then merge it into `main` when it is ready to release.
- Keep a branch for each supported Minecraft version or patch line, such as `26.3` or `26.1.x`. When moving `main` to a new version, preserve the previous version on its own branch.
- When someone requests an update for an older Minecraft version, make and test it on that version's branch. Use the dependencies and compatibility range appropriate to that branch.
- Tag the latest version's release from `main` and older-version releases from their maintenance branches. The version tag triggers the publishing workflow for GitHub Releases, Modrinth, and CurseForge.

# Code layout

- Keep new code separate from existing code. Put each feature in its own files, and in its own package when it needs several.
- Scaffold new features beside the existing code, not inside it. Abstract new logic into its own classes instead of growing or rewriting existing ones.
- Respect the code that is already there: when adding a feature, change existing files only where the new code has to connect to them.
- Put all tests in the top-level `tests/` folder, never next to the code in `src/`.

# Subtraction

- Design by subtraction. Before adding something to the interface, look for what can be removed, and ship the least that works.
- Show, don't explain. Use an icon, a color or a single word ("Villager", not "Not found yet: buy it from a villager").
- Keep instructions out of the game: no hint lines, no "left-click to..." tooltips, no sentences describing a state. Explain how a feature works in the README instead; that is what it is for.
- Reuse Minecraft's own words and translation keys where they exist.
- "Decloud" means removing the nonsense text everywhere: hints, instructions, filler and sentences that explain what is already visible. It never means removing features. Keep every feature and what it can do unless the maintainer asks for it to go.
- Put experimental features behind a flag in the config's Labs category (`labs/LabsConfig.java`), off by default.

# README

- The README has a Slop Line. Everything above it belongs to the maintainer, and everything below it is written by AI.
- Put any README text you write below the Slop Line. Change text above it only when the maintainer asks for that specific change.
- Never move or remove the Slop Line unless the maintainer asks.
