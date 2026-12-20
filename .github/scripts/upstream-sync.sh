#!/usr/bin/env bash
# Opens a pull request that merges the newest release of aPS3e into main4, if it isn't there yet.
#
# aPS3e's tags don't point at the sources of its releases. Those are the commits named after a version
# ("2.44") on its newest main branch (main4 as of 2.44).
#
# Run by .github/workflows/aps3e-releases.yml. With DRY_RUN=true it only reports what it would do.
set -euo pipefail

upstream=https://github.com/aenu1/aps3e.git
base="${BASE:-main4}"
dry_run="${DRY_RUN:-false}"

git fetch --quiet origin "$base"
git fetch --quiet --no-tags "$upstream" '+refs/heads/main*:refs/upstream/main*'

newest="$(git for-each-ref --format='%(refname)' 'refs/upstream/main*' | sort -V | tail -1)"
release="$(git log --format='%H %s' "$newest" | grep -m1 -E '^[0-9a-f]+ [0-9]+(\.[0-9]+)+$' || true)"
if [[ -z "$release" ]]; then
  echo "No release of aPS3e found on ${newest#refs/upstream/}" >&2
  exit 1
fi
commit="${release%% *}"
version="${release#* }"

if git merge-base --is-ancestor "$commit" "origin/$base"; then
  echo "$base has aPS3e $version; no newer release"
  exit 0
fi

branch="upstream/$version"
if git ls-remote --exit-code --heads origin "$branch" > /dev/null; then
  echo "$branch already exists, so its pull request is open or was closed"
  exit 0
fi

git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git checkout --quiet -B "$branch" "origin/$base"
conflicts=""
if ! git merge --quiet --no-edit -m "Merge aPS3e $version" "$commit"; then
  conflicts="$(git diff --name-only --diff-filter=U)"
  git merge --abort
  # The branch is then aPS3e's release as is, and the pull request shows the conflicts.
  git checkout --quiet -B "$branch" "$commit"
fi

if [[ "$dry_run" == true ]]; then
  echo "Would push $branch and open a pull request to merge aPS3e $version into $base."
  if [[ -n "$conflicts" ]]; then
    printf 'The merge conflicts in:\n%s\n' "$conflicts"
  else
    git diff --stat "origin/$base" HEAD | tail -1
  fi
  exit 0
fi

git push --quiet origin "$branch"

body="aPS3e $version is [out](https://github.com/aenu1/aps3e/releases/tag/$version). This merges its sources into $base. Update versionCode and versionName in app/build.gradle.bak before merging."
if [[ -n "$conflicts" ]]; then
  body+="

The merge conflicts, so this branch is aPS3e $version as released. To resolve it:

\`\`\`sh
git fetch origin
git checkout $branch
git merge origin/$base
# fix the conflicts, then
git commit
git push origin $branch
\`\`\`

Conflicting files:

$(sed 's/^/- `/; s/$/`/' <<< "$conflicts")"
else
  body+="

The Android build runs on this branch; its APK is attached to the run."
fi
body+="

After merging and testing it, tag the merge commit \`$version-romm.1\` to publish a release."

gh pr create --repo "$GITHUB_REPOSITORY" --base "$base" --head "$branch" \
  --title "Merge aPS3e $version" --body "$body"

if [[ -z "$conflicts" ]]; then
  gh workflow run android.yml --repo "$GITHUB_REPOSITORY" --ref "$branch"
fi
