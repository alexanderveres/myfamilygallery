---
name: 21st-ui-explore
description: Use when the user asks for visual alternatives, concepts, a redesign direction, or is undecided about how an interface should look. Compare distinct, usable directions grounded in this project's Vue UI and relevant 21st.dev references; do not use for a straightforward implementation with a settled direction.
---

# Explore UI directions

Offer meaningful product choices while keeping the existing application and its constraints in view.

## Workflow

1. Inspect the relevant screen and existing styles. Read `.21st/design.json` or `.21st/DESIGN.md` if present and preserve explicit product decisions.
2. Find relevant 21st.dev references where useful. Its component catalog is React-oriented; use it to inform Vue implementations rather than presenting React code as directly installable here.
3. Propose three named directions that differ in at least two practical ways, such as content hierarchy, navigation, density, composition, or interaction. Do not present color-only variations as distinct directions.
4. Keep required content, the Vue stack, established project constraints, accessibility, and responsive behavior consistent across the alternatives.
5. Show comparable previews if feasible. Otherwise, describe the alternatives clearly and include a concise comparison of their user impact and tradeoffs.
6. Recommend a direction with reasons, while leaving the choice to the user. After selection, remove abandoned experimental variants and record the choice in `.21st/design.json` if the project uses that design context.

## Each direction should explain

- Its name and the user need it serves.
- The meaningful differences from the other options.
- Which project conventions and references it uses.
- Relevant accessibility or responsive considerations.
- When this direction is the best fit.

## References

- [21st.dev UI explore skill](https://21st.dev/.well-known/skills/21st-ui-explore/SKILL.md)
- [21st.dev component catalog](https://21st.dev/community/components)
