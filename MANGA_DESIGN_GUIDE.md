# Arsenal UI direction: Manga

Use this guide to build Arsenal, a personal collection of small utilities such as medicine reminders and a decision wheel. The target is Komi Store's **Manga personality**: an expressive comic-panel treatment with inked edges, paper-like surfaces, loud display type, and hand-drawn energy. Keep the interface practical and readable; the manga styling should help people notice actions and state.

## Reference

The project describes Manga as a bold inked comic-panel look with loud display type, textured Day / Night / Nord themes, and hand-drawn energy. It remains a visual personality layered over the app's features. Use those traits as the reference; do not reproduce Komi Store screens, logos, or assets. The screenshot in `manga-design-reference.html` is an original Arsenal concept showing the dashboard, wheel, and reminder list.

Sources: [Komi Store repository](https://github.com/komi-store/komi-store) · [Manga personality announcement](https://github.com/komi-store/komi-store/discussions/821)

## Visual rules

- **Ink first:** use near-black outlines (2–3 px) around cards, controls, and key panels. Prefer crisp corners or lightly irregular shapes over soft, floating material cards.
- **Print-like depth:** use a small hard shadow offset (about 3–6 px), with no blur. Add a restrained paper grain or halftone texture to the page background. Keep text and controls on clean, solid surfaces.
- **Paper plus a few accents:** proposed light palette: paper `#F4EFDF`, ink `#171714`, red `#ED5B48`, sky `#83B8E2`, yellow `#F4CA55`, leaf `#89B77B`, white `#FFFDF6`. Treat these as Arsenal starter tokens, not Komi Store's official values. Keep most of each screen paper/ink; reserve bright colors for actions, statuses, and featured panels.
- **Hierarchy like a page:** use a strong, compact headline; small uppercase mono labels for time, category, and state; then calm body copy. Suggested fonts: Space Grotesk for display/UI and DM Mono for labels and data. Fall back to system sans and monospace if unavailable.
- **Panel composition:** group related content in bordered panels. Vary panel size and accent color slightly to create rhythm, but keep a consistent grid, spacing, and alignment. Add a small burst, stamp, or skewed label sparingly for emphasis.
- **Controls:** primary buttons are high-contrast, square-ish, outlined, and visibly pressed with a short shadow shift. Chips and status labels should read as labels, not decoration. Give all controls clear focus and pressed states.
- **Motion:** make a wheel spin with a clear stop and result. Use short, purposeful transitions for button press, panel entry, and reminder completion. Do not animate routine reading content or rely on motion to communicate state.
- **Night/Nord:** support alternate dark and cool blue-gray palettes by swapping semantic tokens, while preserving contrast, panel borders, and the print texture at low intensity.

## App structure

- **Dashboard:** welcoming headline, next reminder with a direct completion action, and a compact grid/list of available tools. Make the next useful action visible without scrolling.
- **Spin the wheel:** wheel is the visual anchor; list editable options beside/below it; include add/remove, spin, and a readable last-result panel. Never encode option names by color alone.
- **Medicine reminders:** show medicine name, dose/instruction, scheduled time, and an explicit Taken / Up next state. Add reminder and history actions. Keep the schedule scannable and avoid decorative clutter around medication details.
- **Shared navigation:** use short labels and a consistent way back to the toolkit. On narrow screens, stack panels and keep the primary action near its content.

## Build checklist

1. Define semantic color, border, shadow, spacing, type, and shape tokens before styling individual pages.
2. Build reusable panel, button, chip, status, and section-heading components.
3. Apply the same visual grammar to empty, loading, success, and error states.
4. Check text contrast, keyboard focus, touch target size, and narrow layouts. Keep labels explicit and body text comfortably readable.
5. Treat `manga-design-reference.html` as a visual direction and layout example, not a pixel-perfect specification. Its rendered overview is `manga-design-reference.png`.
