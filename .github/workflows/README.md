Workflow dependencies
---------------------

The actions used by these workflows and by `.github/actions` are locked in
`actions.lock`. After changing a `uses:` line, run `gh actions-lock` at the
repository root and commit the updated lockfile. `gh actions-lock` is a
GitHub CLI extension: `gh extension install github/gh-actions-lock`
([how-to](https://docs.github.com/en/actions/how-tos/secure-your-work/lock-workflow-dependencies)).
