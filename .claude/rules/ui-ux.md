# UI, motion, UX, color, and accessibility standards

These standards are mandatory for every UI screen/component implementation and review in Sheiri. Read the relevant reference before making a substantial design decision; use the native Android/Compose equivalent where a web reference describes browser-only behavior.

## Reference sources
- UI Skills: https://github.com/ibelick/ui-skills (apply the relevant baseline-ui, improve-ui, and fixing-accessibility guidance, adapted to native Android Compose)
- Material 3 UI and layout: https://m3.material.io/
- Responsive design fundamentals: https://web.dev/learn/design
- Animation principles: https://developer.mozilla.org/en-US/docs/Web/CSS/CSS_animations/Using_CSS_animations
- Reduced motion principles: https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-reduced-motion
- Usability heuristics: https://www.nngroup.com/articles/ten-usability-heuristics/
- Accessibility standards: https://www.w3.org/WAI/standards-guidelines/wcag/
- WCAG contrast minimum: https://www.w3.org/WAI/WCAG21/Understanding/contrast-minimum.html
- Contrast checking: https://webaim.org/resources/contrastchecker/

## Design system
- Use semantic design tokens for color, spacing, typography, shape, and motion. Do not introduce one-off hardcoded values in individual composables.
- Keep tokens centralized and semantic (for example: background, surface, primary text, secondary text, outline, accent, error, selected state).
- Preserve Sheiri's established visual identity unless the task explicitly requests a redesign. Current direction: warm ivory/charcoal neutrals with a restrained warm amber accent; no green or blue accents. Do not add gradients, gloss, decorative effects, or new accent colors without a clear requirement.
- Apply UI Skills as design guidance, not as a web-stack migration: do not add Tailwind, React, browser APIs, or web-only dependencies to this native Android app.
- Maintain hierarchy, readable typography, consistent spacing, and layouts that adapt to narrow screens, large font scales, and changing content.

## Interaction states and UX
- Consider default, pressed, focused, selected, disabled, loading, empty, and error states wherever relevant. Hover is supplementary on Android and must not be the only way to access an action.
- Keep actions discoverable, labels clear, feedback timely, and destructive actions recoverable where practical.
- Follow NN/g heuristics: system status visibility, real-world language, user control/undo, consistency, error prevention, recognition over recall, and concise recovery guidance.
- Preserve state and scroll position when expanding, sorting, navigating, or updating content unless the interaction clearly requires otherwise.

## Motion
- Motion must communicate cause, hierarchy, continuity, or feedback. Do not animate merely for decoration.
- Prefer short, interruptible Compose animations and animate visual properties with Compose animation APIs or `graphicsLayer` where appropriate. Avoid expensive repeated recomposition, unnecessary layout work, and animations that block input.
- Provide a reduced-motion path. On Android, respect system animator/reduced-motion preferences using platform settings and Compose-aware behavior; the CSS `prefers-reduced-motion` reference is a principle, not an Android API.
- Keep animations functional without motion and ensure rapid repeated input does not leave stale or conflicting animation state.

## Accessibility and contrast
- Meet WCAG 2.2 AA intent, using the supplied WCAG 2.1 contrast minimum as the explicit contrast reference: at least 4.5:1 for normal text and 3:1 for large text and meaningful UI graphics/components.
- Check every foreground/background pairing in both light and dark themes, including disabled/selected states, hints, icons, borders, dialogs, sheets, and text fields. Do not assume a palette passes because its base colors look distinct.
- Support TalkBack semantics, meaningful content descriptions, logical traversal order, scalable text, and sufficiently large touch targets.
- Support keyboard navigation and visible focus indication for external keyboards and other applicable input devices. Do not treat mouse hover as a substitute for focus.
- Never convey status or meaning through color alone.

## Required pre-finish audit
Before marking a screen or component complete:
1. Review its semantic tokens and remove newly introduced one-off styling values.
2. Inspect light and dark themes and calculate/check relevant contrast pairs against the thresholds above.
3. Exercise applicable interaction states, including empty/loading/error states and rapid/repeated input.
4. Check narrow mobile layouts, scrolling, large font scale, TalkBack semantics, touch targets, and external-keyboard focus where applicable.
5. Check motion purpose, interruption, performance, and reduced-motion behavior.
6. Fix discovered violations before finishing. Report any check that could not be performed; never claim an unperformed audit passed.
