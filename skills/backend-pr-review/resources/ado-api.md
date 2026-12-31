# Azure DevOps REST (on-prem, Windows credentials)

PowerShell, from the repo root. Auth is `-UseDefaultCredentials`; no PAT, no `az`.

## Base URL

Derive from `git remote get-url origin`:
`https://<host>/<collection>/<project>/_git/<repo>` → `https://<host>/<collection>/<project>/_apis/git/repositories/<repo>`

```powershell
$remote = git remote get-url origin
$api = $remote -replace '/_git/', '/_apis/git/repositories/'
$pr  = "$api/pullrequests/<id>"
$v   = 'api-version=6.0'
```

## Fetch

```powershell
$meta = Invoke-RestMethod "$pr`?$v" -UseDefaultCredentials
$src  = $meta.lastMergeSourceCommit.commitId
$tgt  = $meta.lastMergeTargetCommit.commitId
# $meta.title, .description, .createdBy.displayName, .sourceRefName, .targetRefName

$its  = Invoke-RestMethod "$pr/iterations?$v" -UseDefaultCredentials
$last = $its.value[-1].id
$changes = Invoke-RestMethod "$pr/iterations/$last/changes?$v" -UseDefaultCredentials
$changes.changeEntries | ForEach-Object { "$($_.changeType) $($_.item.path)" }

$threads = Invoke-RestMethod "$pr/threads?$v" -UseDefaultCredentials
# existing comments: $threads.value | ? { -not $_.isDeleted } | % { $_.threadContext.filePath; $_.comments.content }

git fetch origin
git diff "$tgt...$src" -- <paths>
```

## Work items (scope)

```powershell
$links = Invoke-RestMethod "$pr/workitems?$v" -UseDefaultCredentials   # $links.value: id, url
$item  = Invoke-RestMethod "$($links.value[0].url)?`$expand=relations&$v" -UseDefaultCredentials
# $item.fields: 'System.WorkItemType', 'System.Title', 'System.State', 'System.Description',
#               'Microsoft.VSTS.Common.AcceptanceCriteria' (HTML; tasks often keep AC in Description)
# $item.relations: Hierarchy-Reverse = parent story, Dependency-Reverse = predecessor; GET their .url the same way
```

## Post a file comment

`line` is the line number in the source (right) file. Build the body as UTF-8 bytes; Windows PowerShell 5.1 otherwise mangles non-ASCII.

```powershell
function Post-Thread($body) {
  $json  = $body | ConvertTo-Json -Depth 6
  $bytes = [Text.Encoding]::UTF8.GetBytes($json)
  Invoke-RestMethod "$pr/threads?$v" -Method Post -UseDefaultCredentials `
    -ContentType 'application/json; charset=utf-8' -Body $bytes
}

Post-Thread @{
  comments      = @(@{ parentCommentId = 0; content = '<comment>'; commentType = 1 })
  status        = 1   # active
  threadContext = @{
    filePath       = '/src/main/java/.../Foo.java'   # leading slash, as in changeEntries
    rightFileStart = @{ line = 42; offset = 1 }
    rightFileEnd   = @{ line = 42; offset = 1 }
  }
}
```

General comment: same call without `threadContext`.

Edit a posted comment (the first comment of a thread has id 1):

```powershell
$bytes = [Text.Encoding]::UTF8.GetBytes((@{ content = '<comment>' } | ConvertTo-Json))
Invoke-RestMethod "$pr/threads/<threadId>/comments/1?$v" -Method Patch -UseDefaultCredentials `
  -ContentType 'application/json; charset=utf-8' -Body $bytes
```

The response's `id` is the thread id; report it to the user.
