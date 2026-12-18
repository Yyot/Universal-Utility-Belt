# Contributing

## Branch workflow

- `main` is the stable, release-ready branch.
- `develop` is the integration branch for completed feature work awaiting the next stable merge.
- Create focused branches from `develop`:
  - `feature/<short-name>` for features
  - `fix/<short-name>` for bug fixes
  - `compat/<platform-or-mod>` for compatibility work
  - `docs/<short-name>` for documentation
- Do not develop directly on `main` or `develop`.

## Pull request flow

1. Create a branch from the latest `develop`.
2. Make focused commits with descriptive messages.
3. Build the project and review the diff.
4. Open a pull request targeting `develop`.
5. Confirm CI passes and review any behavior/UI impact.
6. Merge into `develop` after review.
7. Promote a tested `develop` snapshot to `main` with a separate pull request when it is release-ready.

## Compatibility and UI safeguards

- Preserve finalized Fabric behavior when implementing platform parity.
- Do not change the radial wheel or belt inventory UI without explicit approval.
- Keep the settings screen as the single source of truth for configuration UI.
- Keep optional integrations optional; avoid introducing unnecessary runtime dependencies.
- Distinguish CI build success from in-game testing. Never describe a feature as runtime-tested unless it has actually been tested in game.

## Release discipline

- Keep `main` buildable and suitable for releases.
- Prefer pull requests over direct pushes.
- Do not force-push shared branches.
- Include a concise summary, test evidence, and any known limitations in pull requests.
