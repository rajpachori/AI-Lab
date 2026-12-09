---
description: Where the project stands — version, last commit, remote sync, working tree
---

Report the project state in at most six lines, then stop.

!`git status -sb`
!`git log --oneline -3`
!`git grep -n -e versionCode -e versionName -- app/app/build.gradle.kts`
!`git rev-parse --short HEAD origin/main`

Summarise as:

- version and versionCode
- last commit
- whether `main` is in sync with `origin/main`, or ahead/behind by how much
- which files are modified or untracked

Do not run a build, do not change any file, and do not suggest a release unless the
working tree is clean and out of sync with origin.
