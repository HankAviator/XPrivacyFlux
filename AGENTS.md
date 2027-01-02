## Branches

- Use `dev` for general development, fixes and testing. Keep `master` for releases.
- When asked to publish a new version, validate the release on `dev`, then switch to `master` and run `git rebase dev`. Verify the release commit and publish from `master`. Return to `dev` for further work.

## LSPosed releases

- When bumping the version, write `docs/releases/<version>.md` in English. Use short bullets describing what users will notice, who is affected, and any action needed. Avoid commit lists and internal implementation details.
- Keep the title to the version alone. The workflow adds a GitHub comparison link and previews the LSPosed notes in the manual release run summary.

## Android UI and design

- Use the `$material-design-3` skill for Android UI design, implementation, changes and reviews. Its pinned source is in `.agents/skills/material-design-3`. If missing, run `git submodule update --init -- .agents/skills/material-design-3`.
- Follow Material 3 and Material 3 Expressive guidance supported by the installed libraries. Preserve Android Views and XML unless a migration is explicitly requested.
- Respect the user's theme and Monet preferences. Prefer semantic theme attributes and native components.
- Check light, dark and dynamic colors, accessibility, touch targets and text scaling. Validate visible behavior on a connected Android device and report any untested states.
