# Contributing

## Branch roles

- `main` — stable, release-ready code only. Promote tested changes here through a pull request from `develop`.
- `develop` — primary integration branch and source for new work.
- `review` — staging branch for human review before changes are accepted into `develop`.
- `images-preview` — image-only workspace. Use it exclusively for belt texture/image work and visual review. Do not put Java code, build files, documentation, or general feature work here.
- `backup/<description>` — immutable restore points created before risky edits or asset replacement.
- Short-lived work branches — focused feature, bug-fix, compatibility, asset-promotion, or documentation work.

## Standard change flow

1. Start a focused work branch from the latest `develop`:
   - `feature/<short-name>`
   - `fix/<short-name>`
   - `compat/<platform-or-mod>`
   - `assets/<short-name>`
   - `docs/<short-name>`
2. Make the smallest coherent change and commit it with a descriptive message.
3. Build/test the affected targets and inspect the complete diff.
4. Open a pull request from the work branch into `review`. Include validation evidence and disclose anything not tested in game.
5. Review the change on `review`. Once approved, promote `review` into `develop` with a pull request. Treat this as a promotion of the reviewed snapshot; do not include unreviewed work intentionally.
6. After that promotion PR is merged, synchronize `review` with the updated `develop` using a separate pull request with `develop` as the source and `review` as the target. This is a merge-forward sync, not a reset.
7. Review the sync PR's full diff. It must bring the newly promoted `develop` history into `review` without removing or rewriting other work already on `review`. Resolve any conflicts explicitly and inspect the result before merging.
8. Merge the sync PR into `review` only after the diff is verified. If the sync PR would discard changes, unexpectedly alter files, or cannot be reconciled confidently, stop and investigate rather than forcing the branches into alignment.
9. Start subsequent work branches from the latest `develop`, not from a stale local copy. Open their PRs into the synchronized `review` branch.
10. Promote a tested `develop` snapshot into `main` with a separate release pull request. Tag releases from `main`.

Never force-push, reset, or delete/recreate the shared `review` or `develop` branches to synchronize them. Do not use a direct push to make the branches appear aligned. The `develop` → `review` sync pull request is the normal, auditable synchronization mechanism. Do not start another promotion cycle until the previous `review` → `develop` promotion and its follow-up sync have been completed, unless the user explicitly chooses to manage parallel review work.

Do not develop directly on `main`, `develop`, or `review`. Do not force-push shared branches.

## Image-only workflow and promotion

1. Create a dated backup branch from the exact source branch before changing existing textures.
2. Use `images-preview` exclusively for image/texture experimentation and visual review. Keep it limited to the relevant image assets; do not modify model geometry, UVs, code, GUI, documentation, or unrelated files during an image pass.
3. Show the actual committed PNGs for review. Mockups and generated alternatives are not replacements for the in-game assets until their exact files have been inspected and approved.
4. Do not merge `images-preview` directly into `review`, `develop`, or `main`.
5. Only after the user explicitly approves specific image revisions, create a focused branch named `assets/<description>` from the latest `develop`.
6. Copy only the explicitly approved image files from `images-preview` into that asset branch, preserving their repository paths and required dimensions. Do not merge the preview branch or bring its unrelated commit history into the asset branch.
7. Inspect the asset branch diff and verify that it contains only the approved image changes. Confirm that no unapproved images, code, models, UI, documentation, or unrelated assets changed.
8. Open a pull request from the focused asset branch into `review`. Include the approved file list and visual/build validation evidence.
9. After review and approval, promote the change through the normal `review` to `develop` process. Leave `images-preview` available for further experimentation; promotion must not modify or merge it.

Unapproved image experiments must never enter the production development flow. If an approved image needs further edits, repeat the approval and focused-promotion process for the revised files.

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
