# AI-Lab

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

## Working in a project

Open an OpenCode session in the project folder, not in `AI-Lab` itself:

```powershell
cd "C:\AI-Lab\OpenCode\Expense Manager"
```

Build, test and release steps for Expense Manager live in that project's `AGENTS.md`.

Artifacts (`build-artifacts/`, `demo/`, Gradle `build/`) are git-ignored at every depth.
