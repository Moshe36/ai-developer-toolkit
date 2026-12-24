# Reference releases

Hand out only `step-N.bundle` after step N. From the participant's `library` clone, save each bundle beside the clone and run the matching commands below. First commit your work or stash it with `git stash push --include-untracked`, and check `git status` is clean. Git can carry uncommitted changes to the new branch.

```powershell
git fetch --no-tags ..\step-0.bundle refs/heads/solution/step-0
git switch -c continue-after-step-0 FETCH_HEAD

git fetch --no-tags ..\step-1.bundle refs/heads/solution/step-1
git switch -c continue-after-step-1 FETCH_HEAD

git fetch --no-tags ..\step-2.bundle refs/heads/solution/step-2
git switch -c continue-after-step-2 FETCH_HEAD

git fetch --no-tags ..\step-3.bundle refs/heads/solution/step-3
git switch -c continue-after-step-3 FETCH_HEAD
```

Each bundle contains the history needed for that step, but no later solution. The facilitator can regenerate all four by running `..\Build-Releases.ps1` from this folder.
