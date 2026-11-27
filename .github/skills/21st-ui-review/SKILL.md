---
name: 21st-ui-review
description: Use when asked to audit, critique, or quality-check existing UI for usability, accessibility, consistency, responsiveness, or interaction defects. Report evidence-based findings first; use 21st-ui-build when the main request is to create or redesign UI.
---

# Review UI with evidence

Inspect the implementation and distinguish reproducible problems from optional design opinions.

## Workflow

1. Read the applicable project instructions, the relevant Vue source, and `.21st/design.json` or `.21st/DESIGN.md` if present.
2. Inspect actual component structure and states before making claims. If the 21st CLI is already available, run `21st review <path>` as an additional deterministic check; do not assume it is installed.
3. Check semantic controls and labels, keyboard access and focus, image alternatives, disabled and loading states, small-screen overflow, reduced-motion behavior, and consistency with existing styles.
4. Group results into concrete defects, design-system inconsistencies, accessibility or interaction concerns, responsive risks, and clearly labeled subjective suggestions.
5. Order findings by impact and include file and line references. Only apply fixes that are unambiguous and preserve intended behavior; do not silently redesign the interface.
6. Run relevant project checks after fixes and re-inspect any issue reported as resolved.

## Output

Lead with actionable findings and their evidence. Keep recommendations separate from proven defects. If no issue is substantiated, state what was inspected and what checks were run.

## References

- [21st.dev UI review skill](https://21st.dev/.well-known/skills/21st-ui-review/SKILL.md)
- [21st.dev MCP and CLI](https://21st.dev/mcp.md)
