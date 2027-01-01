// OpenCode V2 plugin: same verify gate as the Claude/Codex/VS Code hooks, sharing hooks/verify-core.mjs.
import type { Plugin } from "@opencode/plugin"
import { appendEdits, editedPaths, gate, trackingDir } from "../../hooks/verify-core.mjs"

export default {
  id: "verify-gate",
  async setup(ctx) {
    const projectDir = ctx.location.directory

    await ctx.tool.hook("execute.after", (event) => {
      if (event.status !== "completed") return
      try {
        appendEdits(trackingDir(projectDir, event.sessionID), event.tool, editedPaths(event.tool, event.input, projectDir))
      } catch {
        // tracking is best-effort; never break the session
      }
    })

    await ctx.session.hook("experimental.idle", async (event) => {
      if (event.background.some((work) => work.sessionID === event.sessionID)) return
      try {
        const result = await gate(projectDir, event.sessionID)
        if (result.block) await ctx.session.synthetic({ sessionID: event.sessionID, text: result.reason })
      } catch {
        // a broken gate must never trap the session
      }
    })
  },
} satisfies Plugin.Plugin
