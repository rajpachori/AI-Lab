---
description: Pull a Jira issue into the PRD and record its key
---

Ingest Jira ticket `$ARGUMENTS` into this project.

Use the `jira-requirements` skill and follow it exactly:

1. Fetch the issue over the `atlassian` MCP server, including description,
   acceptance criteria and parent/epic. If the server is not signed in, say so and
   stop — do not guess the content.
2. Check `docs/decisions.md` first. If the ticket contradicts a recorded decision,
   stop and report the conflict instead of editing.
3. Add or update rows in `docs/requirements.md` using the existing prefix and table
   conventions, without renumbering anything.
4. Record or update the key in `docs/jira-map.md`.

Then report the key, the requirement IDs touched, what was already covered, and any
conflict that needs my decision. Do not post to Jira yet.
