import { Plugin } from "@opencode/plugin"

/**
 * Release guard for Expense Manager.
 *
 * Blocks `git commit -m "Release vX.Y.Z: ..."` unless the working copy actually
 * contains the release ritual: a versionName bump to that exact version, a new
 * `Dxx` row in docs/decisions.md, and a `**X.Y.Z:**` bullet in docs/progress.md.
 *
 * The guard only inspects; it never edits. Bypass a false positive with
 * `RELEASE_GUARD=off` anywhere in the command.
 */

const RELEASE_COMMIT = /\bgit\s+commit\b[^\n]*?\bRelease v(\d+\.\d+\.\d+)\b/i
const BYPASS = /\bRELEASE_GUARD=off\b/

const REQUIRED_FILES = [
  "app/app/build.gradle.kts",
  "docs/decisions.md",
  "docs/progress.md",
]

type Guard = {
  version: string
  problems: string[]
}

function escapeRegExp(value: string) {
  return value.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")
}

function normalise(file: string) {
  return file.replaceAll("\\", "/").replace(/^\.\//, "")
}

// Git reports paths relative to the repository root, which is the AI-Lab umbrella
// directory, so project files arrive as "OpenCode/Expense Manager/<file>". Match on
// the suffix so the guard survives a change of parent folders.
function sameFile(changedPath: string, projectPath: string) {
  return changedPath === projectPath || changedPath.endsWith(`/${projectPath}`)
}

async function inspect(ctx: any, command: string): Promise<Guard | undefined> {
  const match = RELEASE_COMMIT.exec(command)
  if (!match || BYPASS.test(command)) return undefined

  const version = match[1]
  const problems: string[] = []

  try {
    const status = await ctx.vcs.status()
    const files: { file: string }[] = Array.isArray(status) ? status : (status?.data ?? [])
    const changed = files.map((entry) => normalise(entry.file))
    for (const file of REQUIRED_FILES) {
      if (!changed.some((path) => sameFile(path, file))) {
        problems.push(`${file} has no uncommitted change`)
      }
    }

    if (problems.length === 0) {
      const diffResult = await ctx.vcs.diff({ mode: "working", context: 3 })
      const diffs: { file: string; patch: string }[] = Array.isArray(diffResult)
        ? diffResult
        : (diffResult?.data ?? [])
      const patchOf = (file: string) =>
        diffs.find((entry: { file: string }) => sameFile(normalise(entry.file), file))?.patch ?? ""

      const versionName = new RegExp(
        `^\\+\\s*versionName\\s*=\\s*"${escapeRegExp(version)}"\\s*$`,
        "m",
      )
      if (!versionName.test(patchOf("app/app/build.gradle.kts"))) {
        problems.push(`build.gradle.kts does not set versionName = "${version}"`)
      }
      if (!/^\+\|\s*D\d+\s*\|/m.test(patchOf("docs/decisions.md"))) {
        problems.push("decisions.md has no new `| Dxx |` row")
      }
      const releaseBullet = new RegExp(
        `^\\+.*\\*\\*${escapeRegExp(version)}:\\*\\*`,
        "m",
      )
      if (!releaseBullet.test(patchOf("docs/progress.md"))) {
        problems.push(`progress.md has no \`**${version}:**\` release bullet`)
      }
    }
  } catch (error) {
    problems.push(`could not read the working copy (${String(error)})`)
  }

  return { version, problems }
}

function message(guard: Guard) {
  return [
    `Release guard blocked v${guard.version}:`,
    ...guard.problems.map((problem) => `- ${problem}`),
    "",
    "Add the missing ritual, or bypass a false positive with RELEASE_GUARD=off.",
  ].join("\n")
}

export default Plugin.define({
  id: "expense-manager.release-guard",
  async setup(ctx) {
    // Primary path: deny the shell permission before the command runs.
    await ctx.permission.hook("evaluate", async (event) => {
      try {
        if (event.action !== "shell") return
        const guard = await inspect(ctx, event.resources.join(" && "))
        if (!guard || guard.problems.length === 0) return

        event.effect = "deny"
        event.message = message(guard)
      } catch (error) {
        console.error("release-guard (permission):", error)
      }
    })

    // Fallback: some shells reach execution without a permission hook firing.
    await ctx.tool.hook("execute.before", async (event) => {
      try {
        if (event.tool !== "shell") return
        const input = event.input as { command?: unknown }
        const command = typeof input?.command === "string" ? input.command : ""
        if (!command) return

        const guard = await inspect(ctx, command)
        if (!guard || guard.problems.length === 0) return

        throw new Error(message(guard))
      } catch (error) {
        if (error instanceof Error && error.message.startsWith("Release guard blocked")) {
          throw error
        }
        console.error("release-guard (tool):", error)
      }
    })
  },
})
