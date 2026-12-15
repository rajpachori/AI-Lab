---
description: Regenerate the single-page pipeline dashboard and open it
---

Regenerate `build-artifacts/dashboard.html` from the current build reports and the Jira
board, then show it.

```powershell
cd "C:\AI-Lab\OpenCode\Expense Manager"
powershell -NoProfile -ExecutionPolicy Bypass -File "tools\dashboard.ps1" -Open
```

What it reads, and therefore what it cannot disagree with:

- `test-results/testDebugUnitTest/*.xml` — tests, failures, slowest suite
- `reports/ktlint/*Check/*.txt` — formatting violations per source set
- `lint-results-debug.txt` — new findings versus the baseline ledger
- `output-metadata.json` + `app-debug.apk` — versionCode, versionName, size
- `git status -sb`, `git log -5` — branch, sync state, recent commits
- `docs/pipeline.md` - the seven pipeline steps and their state
- `docs/jira-snapshot.json`, or the Jira REST API when `JIRA_SITE`, `JIRA_EMAIL` and
  `JIRA_API_TOKEN` are set — board totals, open work, recently closed
- `docs/ci-snapshot.json`, or the Jenkins REST API when `JENKINS_URL`, `JENKINS_USER`
  and `JENKINS_API_TOKEN` are set — last build, its result and duration, tests on the
  runner, and the last eight builds

Notes:

- The page is generated, not committed. `build-artifacts/` is git-ignored.
- If a gate is red the page still renders and says so; the script exits 0 because it
  reports rather than judges.
- Stale numbers mean a task did not re-run. Run `/verify` first if the page looks old.
- Without Jira credentials the board section comes from the snapshot and shows its
  timestamp. To refresh it, re-query the board over MCP and rewrite
  `docs/jira-snapshot.json`.
- Without Jenkins credentials the CI card also falls back to its snapshot. The API token
  lives in the environment only: never write it into `docs/ci-snapshot.json` or anywhere
  else in the repository.
