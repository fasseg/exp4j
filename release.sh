#!/usr/bin/env bash
# Publishes the version in pom.xml to Maven Central, tags it and publishes a GitHub release with the same signed jar.
# A version on Maven Central can't be changed or deleted.
set -euo pipefail
cd "$(dirname "$0")"

fail() {
    echo "error: $*" >&2
    exit 1
}

version=$(mvn -B -q help:evaluate -Dexpression=project.version -DforceStdout)
tag="exp4j-$version"
jar="target/exp4j-$version.jar"
central="https://repo1.maven.org/maven2/net/objecthunter/exp4j/$version"
notes=$(awk -v heading="## $version" '/^## /{found = ($0 == heading); next} found' CHANGELOG.md)

# Check everything before publishing
[[ -n "$notes" ]] || fail "CHANGELOG.md has no section '## $version'"
[[ -z "$(git status --porcelain)" ]] || fail "there are uncommitted changes"
commit=$(git rev-parse HEAD)
branch=$(git symbolic-ref -q --short HEAD) || fail "no branch is checked out"
[[ "$(git ls-remote origin "refs/heads/$branch" | cut -f1)" == "$commit" ]] || fail "$branch is not pushed to origin"

# A tag left by an interrupted run is reused if it marks this commit
local_tag=$(git rev-parse -q --verify "refs/tags/$tag" || true)
remote_tag=$(git ls-remote origin "refs/tags/$tag" | cut -f1)
[[ -z "$local_tag" || "$(git rev-parse "$tag^{commit}")" == "$commit" ]] || fail "tag $tag marks another commit"
[[ -z "$remote_tag" || "$remote_tag" == "$local_tag" ]] || fail "origin has a different tag $tag"

command -v gh > /dev/null || fail "the GitHub CLI (gh) is not installed"
if ! gh auth status --hostname github.com > /dev/null 2>&1; then
    echo "Not logged in to GitHub, starting the login"
    gh auth login --hostname github.com || fail "GitHub login failed"
fi

if curl -sfI "$central/exp4j-$version.pom" > /dev/null; then
    echo "$version is already on Maven Central, continuing with the tag and the GitHub release"
    mkdir -p target
    curl -sf -o "$jar" "$central/exp4j-$version.jar" -o "$jar.asc" "$central/exp4j-$version.jar.asc" \
        || fail "could not download the jar from Maven Central"
else
    # Returns when the version is published, which can take a while
    mvn -B clean deploy -Prelease -DautoPublish=true -DwaitUntil=published
fi

[[ -n "$local_tag" ]] || git tag -a "$tag" -m "exp4j $version" "$commit"
git push origin "refs/tags/$tag"

gh release create "$tag" "$jar" "$jar.asc" --repo fasseg/exp4j \
    --verify-tag --title "exp4j $version" --notes "$notes"

echo "Released $version:"
echo "  https://central.sonatype.com/artifact/net.objecthunter/exp4j/$version"
echo "  https://github.com/fasseg/exp4j/releases/tag/$tag"
