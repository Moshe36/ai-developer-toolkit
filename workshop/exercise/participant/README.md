# Library exercise

Use Windows PowerShell, Git, Maven and JDK 21. Check `mvn -version` uses Java 21; if needed, set `JAVA_HOME` to your JDK 21 directory. Behind the workshop proxy, set `$env:MAVEN_OPTS = '-Djavax.net.ssl.trustStoreType=Windows-ROOT'` before running Maven.

From this folder, create a working clone and run its tests:

```powershell
git clone --branch ex-start .\history.bundle ..\library
Push-Location ..\library
git switch -c exercise
mvn test
Pop-Location
```

After steps 0–3 the facilitator hands out a reference bundle and the commands to fetch it. Save your own work first; switch to the released solution when you are ready to start the next step.

After each step, run the scoring command from this folder, pointing it at your working clone:

```powershell
.\score.ps1 -Project ..\library -Step 0 -Framework Native -SelfReview 2
.\score.ps1 -Project ..\redo-step-2 -Step 5 -RedoStep 2 -Framework Superpowers -SelfReview 3
```

`-SelfReview` is optional (0–3). `-RedoStep` (0–4) is required with `-Step 5` and rejected otherwise; it names the step being repeated (see step 5 below). `-ChecksDir` optionally overrides the supplied checks folder. The command copies the project to a temporary directory, runs Maven there, and appends `workshop-scores.csv` beside your clone; it does not change the clone. The first run may download Maven dependencies and can take several minutes.

Correctness includes applicable earlier checks; step 2 onwards excludes the rule explicitly superseded by ticket 2. Step 4 is a review exercise and has no hidden checks of its own: submit your findings and new checks for human review. Score the main cumulative clone, not the scratch clones used to examine the alternative patches.

Quality compares against the frozen `ex-start` baseline: formatting checks production Java source for tabs and trailing whitespace; ArchUnit checks controllers do not access repositories directly; PMD uses its default rules; CRAP flags methods above 30 using JaCoCo instruction coverage and cyclomatic complexity. Existing violations are not counted again. Tests run separately. These checks are indicators, not a complete code review. A failed or unavailable tool is reported rather than treated as a pass.

The baseline was recorded at `ex-start` revision `c4899d69`; it is not regenerated from your work.

Score your process using the displayed rubric. The script cannot read tokens or cost, so after each step read them from the tool you used for that step, and pass them with the optional `-Tokens` and `-Cost` parameters. They are recorded in `workshop-scores.csv`:

- **OpenCode:** `opencode session list` shows the session ID; `opencode session export <id>` prints JSON. `-Tokens` is `info.tokens` input + output + reasoning + cache read + cache write. `-Cost` is `info.cost` in USD, for example `-Cost "0.897 USD"`.
- **GitHub Copilot CLI:** run `/usage` in that session. `-Tokens` is its input (↑) + output (↓) tokens. `-Cost` is its AI credits, for example `-Cost "12.3 AI credits"`; the CLI shows no USD figure.

```powershell
.\score.ps1 -Project ..\library -Step 0 -Framework Native -SelfReview 2 -Tokens 1234567 -Cost "0.897 USD"
```

Figures are as each tool reports them, so compare runs within one tool.

## Step 5: redo your weakest step

Pick the step you scored weakest (0–4) and redo it with a different framework. Start from the state that step began from, in a fresh clone, so your `library` clone is unchanged. The bundle is the one the facilitator handed out for the previous step, kept in the folder above this one (beside `library`); for step 0 it is `history.bundle` in this folder.

| Redo | Bundle | Branch | Clone to create |
|---|---|---|---|
| step 0 | `history.bundle` | `ex-start` | `..\redo-step-0` |
| step 1 | `..\step-0.bundle` | `solution/step-0` | `..\redo-step-1` |
| step 2 | `..\step-1.bundle` | `solution/step-1` | `..\redo-step-2` |
| step 3 | `..\step-2.bundle` | `solution/step-2` | `..\redo-step-3` |
| step 4 | `..\step-3.bundle` | `solution/step-3` | `..\redo-step-4` |

For example, to redo step 2, from this folder:

```powershell
git clone --branch solution/step-1 ..\step-1.bundle ..\redo-step-2
Push-Location ..\redo-step-2
git switch -c redo-step-2
mvn test
Pop-Location
```

For step 0, use `git clone --branch ex-start .\history.bundle ..\redo-step-0` and the same `git switch -c` and `mvn test` lines. The step 1 redo starts from `solution/step-0`, which still contains the planted bug, so its two new-behaviour checks fail until you fix it again.

Do the redo with the other framework, then score the redo clone:

```powershell
.\score.ps1 -Project ..\redo-step-2 -Step 5 -RedoStep 2 -Framework Superpowers -SelfReview 3
```

Record its tokens and cost as before, answer the three reflection questions for the redo, and compare its score with your original score for that step. A step 4 redo is review-only, so the script reports it without a correctness score.
