---
name: screen-map
description: Find Katari's screens, tabs, activities, dialogs, sheets and menus, the way to each one, and which of them show a given file. Use when a task names or spans the apps' screens (every screen, dialog or settings page that…), when you need the way to a screen to see it on a device or the desktop, or when you need to know where a changed file shows.
---

# Screen map

`./gradlew :tools:screen-map:run --console=plain --warning-mode=all` writes `tools/screen-map/build/screen-map.md` from the current sources. It isn't committed, so run it again after the code changes.

Its sections:

- **Android** and **Desktop**: each app's tree from where it starts, with what each surface opens under it.
- **Ways to each surface**: every screen, tab, activity, dialog, sheet and menu the apps reach, with its file and line, its way from each app's start, and everything that opens it.
- **Files and what draws them**: each file of composables with the surfaces that show it.
- **Not reached from either start**: surfaces the map found no way to, with the code that names each.

Each line starts with the surface's kind (`activity`, `tab`, `screen`, `dialog`, `sheet`, `menu`), so one kind can be searched for, such as every line starting with `- dialog `.
