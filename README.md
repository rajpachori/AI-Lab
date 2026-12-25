# Agentic-Enterprise-EM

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
See [the dashboard section in the project README](OpenCode/Expense%20Manager/README.md#engineering-governance-dashboard)
for what it reports and how to regenerate it with `tools/dashboard.ps1 -Open` or `/dashboard`.

## Working in a project

Open an OpenCode session in the project folder, not in `AI-Lab` itself:

```powershell
cd "C:\AI-Lab\OpenCode\Expense Manager"
```

Build, test and release steps for Expense Manager live in that project's `AGENTS.md`.

Artifacts (`build-artifacts/`, `demo/`, Gradle `build/`) are git-ignored at every depth.
