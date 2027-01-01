## Android UI and design

- Use the `$material-design-3` skill for Android UI design, implementation, changes and reviews. Its pinned source is in `.agents/skills/material-design-3`. If missing, run `git submodule update --init -- .agents/skills/material-design-3`.
- Follow Material 3 and Material 3 Expressive guidance supported by the installed libraries. Preserve Android Views and XML unless a migration is explicitly requested.
- Respect the user's theme and Monet preferences. Prefer semantic theme attributes and native components.
- Check light, dark and dynamic colors, accessibility, touch targets and text scaling. Validate visible behavior on a connected Android device and report any untested states.
