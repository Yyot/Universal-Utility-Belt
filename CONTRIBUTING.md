# Contributing

## Branch roles

- `main` — stable, release-ready code only. Promote tested changes here through a pull request from `develop`.
- `develop` — primary integration branch and source for new work.
- `review` — staging branch for human review before changes are accepted into `develop`.
- `images-preview` — image-only workspace. Use it exclusively for belt texture/image work and visual review. Do not put Java code, build files, documentation, or general feature work here.
- `backup/<description>` — immutable restore points created before risky edits or asset replacement.
- Short-lived work branches — focused feature, bug-fix, compatibility, or documentation work.

## Standard change flow

1. Start a focused work branch from the latest `develop`:
   - `feature/<short-name>`
   - `fix/<short-name>`
   - `compat/<platform-or-mod>`
   - `docs/<short-name>`
2. Make the smallest coherent change and commit it with a descriptive message.
3. Build/test the affected targets and inspect the complete diff.
4. Open a pull request from the work branch into `review`. Include validation evidence and disclose anything not tested in game.
5. Review the change on `review`. Once approved, promote `review` into `develop` with a pull request.
6. Keep `review` aligned with `develop` after each promotion so it remains a clean staging branch for the next change.
7. Promote a tested `develop` snapshot into `main` with a separate release pull request. Tag releases from `main`.

Do not develop directly on `main`, `develop`, or `review`. Do not force-push shared branches.

## Image-only workflow

1. Create a dated backup branch from the exact source branch before changing existing textures.
2. Create or update `images-preview` from that backup/source commit.
3. Keep `images-preview` limited to image assets being reviewed. Do not modify model geometry, UVs, code, GUI, or unrelated files as part of a texture pass.
4. Show the actual committed PNGs for review. Do not treat mockups or generated alternatives as replacements for the in-game assets.
5. After approval, move the approved image changes into the normal work/review flow through a focused pull request. Keep the image-preview branch dedicated to visual work.

## Minecraft version and loader strategy

Do not create permanent branches for every Minecraft version/loader combination by default. Keep shared source and build configuration together while targets can be maintained and tested from the same integration line. Create a long-lived branch such as `26.4-fabric` or `26.4-neoforge` only when that target needs an independently maintained code line or has materially diverged. A build matrix/CI job is preferred when the source is shared.

## Compatibility and UI safeguards

- Preserve finalized Fabric behavior when implementing platform parity.
- Do not change the radial wheel or belt inventory UI without explicit approval.
- Keep the settings screen as the single source of truth for configuration UI.
- Keep optional integrations optional; avoid introducing unnecessary runtime dependencies.
- Distinguish CI build success from in-game testing. Never describe a feature as runtime-tested unless it has actually been tested in game.

## Pull request expectations

Every pull request should state:
- What changed and why.
- Which branch it targets and why.
- Which Minecraft version/loader targets were built.
- What was tested in game, if anything.
- Known limitations and any UI, compatibility, texture, or data-migration impact.

Keep `main` buildable and release-ready. Prefer pull requests over direct pushes.
