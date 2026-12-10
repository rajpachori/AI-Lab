---
name: Jira Requirements
description: Pull a Jira Cloud issue into the project PRD — fetch it over MCP, normalise it into requirement IDs, check it against the decision log, and record the ticket key
---

# Ingest a Jira issue as a requirement

Use when the user gives a Jira key (`EMI-42`, `EXP-7`) or asks to pull requirements
from Jira. The Jira server is the `atlassian` MCP server in `opencode.jsonc`.

Prerequisite: the server must be signed in. If no `atlassian` tools exist, stop and
tell the user to run `/mcps`, select **atlassian**, and complete the browser sign-in.
Never guess issue content.

## 1. Fetch the issue

In Code Mode, find the tools with `search({ namespace: "atlassian" })`, then call the
issue tool (roughly `tools.atlassian.getJiraIssue`) with the key. Capture:

| Field | Why |
| --- | --- |
| Key, summary, status | Traceability and scope |
| Description | The requirement body; ADF markup must be flattened to plain text |
| Acceptance criteria | Usually a custom field or a section in the description |
| Parent / epic, links, labels | Context and dependencies |
| Reporter, updated | Whose requirement this is, and freshness |

Then fetch the parent or epic when the issue is a sub-task, so the requirement is not
read out of context.

## 2. Guard against conflicts — before editing anything

Read `docs/decisions.md` (D01–D73) and the relevant part of `docs/requirements.md`.

**`docs/decisions.md` always wins.** If the ticket contradicts a recorded decision,
or asks for something the project deliberately does not do — an `Income` direction,
deduping historic imports, letting cash/wallet rows into reconciliation, a month
prompt on Bulk transactions — stop. Report the conflict as a table and ask which
side changes. Never resolve it silently and never overwrite a `Dxx` row.

## 3. Map into the PRD

Existing requirement prefixes in `docs/requirements.md`:

| Prefix | Screen / area | Table shape |
| --- | --- | --- |
| `LOG` | Login and OTP | `\| ID \| requirement \| priority \| note \|` |
| `TREE` | Home hierarchy | same |
| `TXN` | Transaction list | same |
| `INFO` | Transaction detail | same |
| `SMS` | SMS ingestion and parsing | same |
| `AC` | Acceptance criteria | `\| AC-nn label \| given/when/then \|` |

Rules:

- Take the next free number for the prefix; never renumber or reorder existing rows.
- One row per testable requirement. Split a ticket that bundles several behaviours.
- Priority is `Must` / `Should` / `Could`, matched to the rest of the document.
- Keep the existing wording style: behaviour, not implementation.
- Preserve the file's formatting and encoding; add rows to the right table rather
  than appending at the end of the file.

## 4. Record the mapping

Maintain `docs/jira-map.md` so a ticket can be re-synced later:

```text
| Jira key | Requirement IDs | Synced | State |
| --- | --- | --- | --- |
| EMI-42 | TREE-04, TREE-05 | 2026-12-10 | in PRD |
```

`State` is `in PRD`, `in progress`, `done` or `dropped`. Update the row on every
re-sync instead of adding a duplicate.

## 5. Write back (read/write is allowed)

Post to Jira only when the change is real:

- After implementation, with tests green: one comment summarising what changed and
  the commit hash.
- Transitioning status, closing an issue, or editing the description requires the
  user's explicit instruction. Never delete an issue or a comment.

## 6. Report

Finish with: the ticket key and summary, the IDs added or changed, anything skipped
because it was already covered, and any conflict that needs a decision. Do not claim a
requirement is implemented — only that it is recorded.
