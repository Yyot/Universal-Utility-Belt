# Implementation status — experimental build

This pass adds source for:
- Persistent belt contents as a custom ItemStack data component.
- A 9-slot client inventory screen.
- Hotbar-to-belt item transfer with an allowlist.
- A utility selection screen.
- Keybinds: G (open belt), R (selector), V (cycle mode), H (enable/disable).
- A first-pass utility item classifier.

Important limitations / expected test points:
- The screen edits the local Trinket ItemStack directly. This is intended for single-player testing;
  multiplayer synchronization is not implemented yet.
- The selector currently displays/selects an item name but does not yet activate that item in-hand.
- Automatic and Passive tool switching are not yet implemented. The modes currently cycle and display
  state only; automatic block-target selection still needs a server-authoritative swap design.
- The Trinkets Updated API and Minecraft 26.4 screen extraction signatures may need small mapping/API
  adjustments when compiled against the exact installed artifacts.
- The source has not been compiled in this environment (only Java 21 is available; target is Java 25).
- Do not test in a valuable world without a backup.
