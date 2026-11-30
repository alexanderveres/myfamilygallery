---
name: 21st-ui-build
description: Use when creating or substantially improving a page, component, or interaction in this project. Check the existing Vue UI and design decisions first, and use 21st.dev as inspiration where it fits. For open-ended visual direction, use 21st-ui-explore first; for critique without implementation, use 21st-ui-review.
---

# Build project-aware UI

Implement the requested interface in the project's existing framework and preserve its established product style.

## Workflow

1. Inspect the target view, related Vue components, project instructions, and existing styles. Check `.21st/design.json` and `.21st/DESIGN.md` if present; do not invent design decisions or claim a design context exists when it does not.
2. Search 21st.dev for relevant references when that can inform the work. Treat its catalog as React-oriented inspiration, not drop-in Vue code. Reuse this project's components and styles, adapting ideas to Vue rather than introducing an unrelated framework or styling system.
3. Implement the chosen direction in the real application. Keep existing behavior intact and account for responsive layouts, keyboard use, visible focus, semantic markup, reduced motion, and loading, empty, and error states where relevant.
4. Run the narrowest relevant project checks. If the 21st CLI is available, review the changed UI with it; do not install tools or components without a clear need.
5. If the user selects a new visual direction, record the decision in `.21st/design.json` when that file is part of the project's design workflow.

## Design guidance

- Follow the project's established typography, spacing, colors, and interaction patterns.
- Prefer existing components and styles over parallel implementations.
- Avoid decorative effects or new dependencies unless they serve the requested experience.
- Verify component compatibility before using code or packages from the 21st catalog.

## Handoff

Summarize the implemented direction, relevant reused or adapted UI references, changed files, and checks performed.

## References

- [21st.dev UI build skill](https://21st.dev/.well-known/skills/21st-ui-build/SKILL.md)
- [21st.dev MCP and CLI](https://21st.dev/mcp.md)
