# Agent roles and authority

The project uses four OpenCode agents led by the Human Tech Lead. Roles are separated by
tool permissions and by the artifacts they hand over, not just by prompt wording.

```text
Human Tech Lead
      | instructions, decisions, approvals
      v
Lead Agent (primary; coordinates, reviews, executes approved git/release steps)
      | delegates and reviews
      +-- Product Owner  (requirements, acceptance criteria, Jira stories)
      +-- Developer      (application code and implementation)
      +-- Tester         (independent verification, tests and evidence)
```

## Authority matrix

| Role | Owns | May edit | Must not |
| --- | --- | --- | --- |
| **Human Tech Lead** | Every decision, scope change, approval, signing material and final release authority | Everything | Delegate a decision that is not recorded in `docs/decisions.md` |
| **Lead Agent** (`lead`) | Coordination: breaking goals into assignments, routing handoffs, reviewing evidence, escalating questions; approved git/release execution (D132); governance dashboard ownership (D135) | Only `tools/dashboard.ps1` directly; runs dashboard generator; after Tester PASS and explicit Human Tech Lead approval: `git add/commit/push/tag/merge` and the release script | Edit other project files, commit/push/tag/merge/release without both Tester PASS and explicit approval, force-push, touch signing material, bypass a role, or invent a decision |
| **Product Owner** (`product-owner`) | PRD requirements, acceptance criteria and Jira stories in `docs/requirements.md`, `docs/jira-backlog.md`, `docs/jira-map.md` | Those three docs; create Epic/Story issues in Jira (when the Lead asks) and read/comment through MCP | Edit code or tests, edit `docs/decisions.md`, transition/close/delete Jira issues without explicit instruction, run shell commands, commit/push |
| **Developer** (`developer`) | Implementation of the approved story | `app/**` except `app/app/src/test/**` and `maestro/**`; runs local build/test commands | Edit tests or `maestro/**`, edit `docs/**`, commit/push/tag/merge/rebase/reset/clean, release |
| **Tester** (`tester`) | Independent verification and test evidence; owns unit tests, Maestro flows and `tools/run-maestro.ps1` | `app/app/src/test/**`, `maestro/**`, `tools/run-maestro.ps1`; runs tests and UI flows | Edit production code, other tools or `docs/**`, weaken or delete existing tests to make a check pass, commit/push/tag/merge/rebase/reset/clean, release |

Permissions are guardrails, not a security sandbox: the Lead and the Human Tech Lead review
the changed files and command evidence before accepting a handoff.

## MCP responsibilities

All five configured MCP servers are part of the SDLC loop. Each role uses only the servers
relevant to its work and reports what it consulted (D131).

| MCP server | Lead | Product Owner | Developer | Tester |
| --- | --- | --- | --- | --- |
| **Atlassian** (Jira) | Read Epic/Story/board context; never write Jira directly | Read, comment and create approved Epic/Story issues in `LAB` with label `expense-manager` | Read assigned story/acceptance criteria only | Read assigned story/acceptance criteria only |
| **GitHub** (read-only) | Verify cited branches, commits, PRs and issues on `origin` | Inspect linked issues/PRs/repository context | Inspect referenced branch, commit, PR, issue or file context | Confirm changed files and commit context |
| **Jenkins** (`expense-manager-verify`) | Inspect build status/revision/stage failures; trigger the verify job on the pushed commit when the Human Tech Lead asks | Not used | Not used (local gates only) | Read build/revision/tests/stage evidence when Lead requests post-push confirmation |
| **SonarQube** (`rajpachori_AI-Lab`) | Read quality gate, coverage, open issues; flag stale analysis | Not used | Read issues affecting files being changed | Read quality gate, coverage and open issues for the verdict |
| **Maestro** | Review Tester's flow evidence only; do not drive it | Not used | Not used | Use Maestro MCP plus `tools/run-maestro.ps1` for device/UI flows and evidence |

No agent changes Jenkins jobs, credentials or controller configuration, changes SonarQube
configuration, writes through the read-only GitHub MCP, or transitions/closes/deletes Jira
issues without explicit Human Tech Lead instruction. If an MCP is unavailable,
unauthenticated or stale, the role reports that explicitly rather than assuming success.

## Governance dashboard ownership

The Lead Agent owns the governance dashboard (D135): it maintains `tools/dashboard.ps1`
and regenerates `build-artifacts/dashboard.html` at cycle close, after post-push
Jenkins/SonarQube verification and after a release. The generated dashboard stays local and
git-ignored (D103, D126); each cycle report includes its path and a short summary.

## Handoff contract

Each handoff travels through the repository and tool outputs, not through a shared chat
context. The Lead requests the next role's work and reviews its returned report.

| From -> To | Required input | Required output / evidence |
| --- | --- | --- |
| Human Tech Lead -> Lead | Goal, ticket key or requirement IDs, constraints, approval to proceed | A coordination plan splitting work by role |
| Lead -> Product Owner | Goal and existing requirements/Jira context | Updated requirement or story with acceptance criteria, requirement IDs and decision references; open questions listed with options and a recommendation; on request, Epic/Story created in Jira `LAB` with label `expense-manager` and keys recorded in the crosswalk docs |
| Product Owner -> Lead | Draft story and any open questions | Confirmed story when all questions are resolved; otherwise an escalation to the Human Tech Lead. No implementation starts on unresolved decisions. Once approved, the Lead asks Product Owner to log the Epic/Story in Jira |
| Lead -> Developer | Approved story, acceptance criteria, requirement IDs, relevant decision rows, Jira key and any relevant GitHub/SonarQube context | Changed file list, implementation summary, local gate results (unit tests, ktlint, lint, debug APK), any SonarQube findings affecting touched files and any blocker |
| Lead -> Tester | Story, acceptance criteria, commit/changed files, implementation summary and relevant Jira/GitHub context | Independent test plan, added/changed tests, Maestro flow evidence, commands run, test counts, failures with requirement IDs, Jenkins/SonarQube evidence when requested, evidence paths and a pass/fail verdict |
| Tester -> Lead | Verification report | If failed, Lead routes the failures back to Developer (and to Product Owner if criteria were ambiguous). If passed, Lead returns the verdict and evidence to the Human Tech Lead |
| Lead -> Human Tech Lead | Completed cycle report | Outcome, artifacts, MCP evidence consulted (Atlassian, GitHub, Jenkins, SonarQube, Maestro), refreshed `build-artifacts/dashboard.html`, risks, open questions, decision proposals and recommended next step. The Human Tech Lead explicitly approves commit/push/tag/merge/release; Lead executes the approved git/release operations (D132) and reports the resulting commit/tag/APK evidence |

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
6. Lead hands the story, changed files and implementation summary to Tester.
7. Tester verifies independently using local checks and Maestro flows plus GitHub,
   Jenkins and SonarQube evidence where applicable. Failures return to Developer;
   ambiguity returns to Product Owner.
8. Tester returns PASS. Lead presents the verdict and evidence to the Human Tech Lead
   and requests explicit approval for the next action (commit, push, tag, merge or
   release). No git/release action happens without both Tester PASS and that approval
   (D132).
9. On approval, Lead performs only the approved git/release operations: stage the
   verified files, commit, push to `origin/main`, tag/merge if approved, and for a
   release run `tools/release.ps1` per `.opencode/skills/release/SKILL.md`. Lead never
   force-pushes or touches signing material, and reports failures to the Human Tech Lead.
10. Lead verifies the `expense-manager-verify` Jenkins build and SonarQube gate for the
    pushed commit when the Human Tech Lead requests CI verification, and reports any
    stale or failing evidence.
11. Lead regenerates `build-artifacts/dashboard.html` with `tools/dashboard.ps1` at cycle
    close, after post-push CI/SonarQube verification and after a release, and reports the
    dashboard path and summary (D135).
12. Lead closes the cycle with a concise report and the audit trail: Jira, GitHub,
    branches/commits/tags, Jenkins, SonarQube, Maestro evidence and decision rows.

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
