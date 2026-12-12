# Minecraft version branches

- Keep `main` on the latest Minecraft version supported by Final Tinted Touch. Develop and test the next version on an update branch, then merge it into `main` when it is ready to release.
- Keep a branch for each supported Minecraft version or patch line, such as `26.3` or `26.1.x`. When moving `main` to a new version, preserve the previous version on its own branch.
- When someone requests an update for an older Minecraft version, make and test it on that version's branch. Use the dependencies and compatibility range appropriate to that branch.
- Tag the latest version's release from `main` and older-version releases from their maintenance branches. The version tag triggers the publishing workflow for GitHub Releases, Modrinth, and CurseForge.
