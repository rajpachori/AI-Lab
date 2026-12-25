# Agentic-Enterprise-EM

This repository is an experiment for Agentic Enterprise: **Lead**, **Product Owner**,
**Developer** and **Tester** agents work in collaboration with the Human Tech Lead, who
owns decisions, approvals, scope and releases. The agents use the project's MCP servers
(Atlassian, GitHub, Jenkins, SonarQube, Maestro) for context and evidence (`D131`); roles,
permissions and handoffs are documented in
[`OpenCode/Expense Manager/docs/agents.md`](OpenCode/Expense%20Manager/docs/agents.md)
(`D128`–`D132`).

Umbrella repository for personal AI and Android experiments. Each project keeps its
own instructions, OpenCode configuration and skills, so a session opened in a project
folder sees only that project's rules.

```text
AI-Lab/
└── OpenCode/
    └── Expense Manager/     Native Android expense tracker (Kotlin + Compose)
```

## Projects

| Path | What it is | Instructions |
| --- | --- | --- |
| `OpenCode/Expense Manager/` | India-only personal expense manager; local-only data, SMS import, PDF statement reconciliation; includes a generated engineering governance dashboard | [`OpenCode/Expense Manager/AGENTS.md`](OpenCode/Expense%20Manager/AGENTS.md) |

## Governance dashboard

The Expense Manager project ships a generated single-page **Governance Dashboard - Expense
Manager** covering its delivery pipeline (seven pipeline steps, the four local gates, signed
release evidence, Jira board, Jenkins CI and recent commits) plus FinOps and Compliance tabs.
Every figure is read from an existing report file so the page cannot disagree with the build.

The dashboard is maintained by the Lead Agent and reflects the same SDLC loop the agents run
on the project's MCP servers (`D131`): **Atlassian** for the Jira board and its snapshot,
**GitHub** (read-only) to confirm commits on the origin, **Jenkins** for
`expense-manager-verify` builds and tests, **SonarQube** for quality-gate and coverage
evidence, and **Maestro** for UI-flow evidence. The Lead regenerates it at cycle close, after
post-push CI verification and after every release (`D135`); it is published at
`OpenCode/Expense Manager/build-artifacts/dashboard.html` as the single committed build
artifact (`D140`), while every other build output stays git-ignored.

See [the dashboard section in the project README](OpenCode/Expense%20Manager/README.md#engineering-governance-dashboard)
for what it reports and how to regenerate it with `tools/dashboard.ps1 -Open` or `/dashboard`.

## Working in a project

Open an OpenCode session in the project folder, not in `AI-Lab` itself:

```powershell
cd "C:\AI-Lab\OpenCode\Expense Manager"
```

Build, test and release steps for Expense Manager live in that project's `AGENTS.md`.

Artifacts (`build-artifacts/`, `demo/`, Gradle `build/`) are git-ignored at every depth,
except the published governance dashboard
(`OpenCode/Expense Manager/build-artifacts/dashboard.html`, `D140`).