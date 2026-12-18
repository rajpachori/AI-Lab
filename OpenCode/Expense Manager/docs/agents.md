# Agent roles and authority

The project uses four OpenCode agents led by the Human Tech Lead. Roles are separated by
tool permissions and by the artifacts they hand over, not just by prompt wording.

```text
Human Tech Lead
      | instructions, decisions, approvals
      v
Lead Agent (primary, coordination only)
      | delegates and reviews
      +-- Product Owner  (requirements, acceptance criteria, Jira stories)
      +-- Developer      (application code and implementation)
      +-- Tester         (independent verification, tests and evidence)
```

## Authority matrix

| Role | Owns | May edit | Must not |
| --- | --- | --- | --- |
| **Human Tech Lead** | Every decision, scope change, merge, release and signing material | Everything | Delegate a decision that is not recorded in `docs/decisions.md` |
| **Lead Agent** (`lead`) | Coordination: breaking goals into assignments, routing handoffs, reviewing evidence, escalating questions | Nothing (read-only) | Edit files, run shell commands, merge/push/release, bypass a role, or invent a decision |
| **Product Owner** (`product-owner`) | PRD requirements, acceptance criteria and Jira stories in `docs/requirements.md`, `docs/jira-backlog.md`, `docs/jira-map.md` | Those three docs; create Epic/Story issues in Jira (when the Lead asks) and read/comment through MCP | Edit code or tests, edit `docs/decisions.md`, transition/close/delete Jira issues without explicit instruction, run shell commands, commit/push |
| **Developer** (`developer`) | Implementation of the approved story | `app/**` except `app/app/src/test/**` and `maestro/**`; runs local build/test commands | Edit tests or `maestro/**`, edit `docs/**`, commit/push/tag/merge/rebase/reset/clean, release |
| **Tester** (`tester`) | Independent verification and test evidence | `app/app/src/test/**`, `maestro/**`; runs tests and UI flows | Edit production code or `docs/**`, weaken or delete existing tests to make a check pass, commit/push/tag/merge/rebase/reset/clean, release |

Permissions are guardrails, not a security sandbox: the Lead and the Human Tech Lead review
the changed files and command evidence before accepting a handoff.

## Handoff contract

Each handoff travels through the repository and tool outputs, not through a shared chat
context. The Lead requests the next role's work and reviews its returned report.

| From -> To | Required input | Required output / evidence |
| --- | --- | --- |
| Human Tech Lead -> Lead | Goal, ticket key or requirement IDs, constraints, approval to proceed | A coordination plan splitting work by role |
| Lead -> Product Owner | Goal and existing requirements/Jira context | Updated requirement or story with acceptance criteria, requirement IDs and decision references; open questions listed with options and a recommendation; on request, Epic/Story created in Jira `LAB` with label `expense-manager` and keys recorded in the crosswalk docs |
| Product Owner -> Lead | Draft story and any open questions | Confirmed story when all questions are resolved; otherwise an escalation to the Human Tech Lead. No implementation starts on unresolved decisions. Once approved, the Lead asks Product Owner to log the Epic/Story in Jira |
| Lead -> Developer | Approved story, acceptance criteria, requirement IDs, relevant decision rows | Changed file list, implementation summary, local gate results (unit tests, ktlint, lint, debug APK) and any blocker |
| Lead -> Tester | Story, acceptance criteria, commit/changed files, implementation summary | Independent test plan, added/changed tests, commands run, test counts, failures with requirement IDs, evidence paths and a pass/fail verdict |
| Tester -> Lead | Verification report | If failed, Lead routes the failures back to Developer (and to Product Owner if criteria were ambiguous). If passed, Lead returns the verdict and evidence to the Human Tech Lead |
| Lead -> Human Tech Lead | Completed cycle report | Outcome, artifacts, risks, open questions, decision proposals and recommended next step. The Human Tech Lead performs the merge/release |

## Decision rule

`docs/decisions.md` is authoritative and outranks Jira. No agent invents an answer in code,
tests, requirements or Jira. If a story exposes a question that is not answered there:

1. Product Owner lists the question, viable options and a recommendation in its report.
2. Lead escalates it to the Human Tech Lead.
3. The Human Tech Lead records the decision in `docs/decisions.md`.
4. Only then does the work proceed.

Only the Human Tech Lead (or a role explicitly instructed by the Human Tech Lead) updates
`docs/decisions.md`. Product Owner proposes decision text; it does not write it.

## Operating loop

1. The Human Tech Lead opens an OpenCode session in the project folder and selects the
   `lead` agent.
2. The Tech Lead gives the Lead a goal, ticket or requirement IDs.
3. Lead asks Product Owner to refine the requirement/story and acceptance criteria,
   including logging the Epic/Story in Jira once approved.
4. Lead resolves escalations with the Tech Lead, then hands the approved story to Developer.
5. Developer implements the story and reports local gates and changed files.
6. Lead hands the story, commit and implementation summary to Tester.
7. Tester verifies independently. Failures return to Developer; ambiguity returns to Product
   Owner. Passed work returns to the Tech Lead for review, commit and release.
8. Lead closes the cycle with a concise report and the audit trail: Jira, branches/commits,
   decision rows and test evidence.

## Agent definitions

The role prompts and permission rules live in `.opencode/agents/`:

- `.opencode/agents/lead.md`
- `.opencode/agents/product-owner.md`
- `.opencode/agents/developer.md`
- `.opencode/agents/tester.md`

`opencode.jsonc` sets `"default_agent": "lead"` so a new session opened in this project
starts with the Lead. Existing sessions keep the agent they started with. In the terminal
TUI, switch agents with the agent list (`Ctrl+X`, then `A`) or `Shift+Tab`; the desktop
app's command palette/agent picker is the equivalent when `/agents` is not listed in the
composer.

## Open questions and pilot

Starting point for the pilot: pick one small Jira-backed story with no open decisions, run it
through the full loop with the Human Tech Lead as the only source of scope and approval, and
record what needed tightening in the role prompts, permissions or handoff contract. Do not
expand to automated orchestration beyond Lead delegation until the pilot passes.
