#!/usr/bin/env bash
# Releases the next version: raises the version number, publishes to Maven Central, tags the commit and publishes a
# GitHub release with the same signed jar. A version on Maven Central can't be changed or deleted.
set -euo pipefail
cd "$(dirname "$0")"

repo="fasseg/exp4j"
# The files that name the version
versioned=(pom.xml README.md CHANGELOG.md)

fail() {
    echo "error: $*" >&2
    exit 1
}

usage() {
    cat << 'EOF'
Usage: ./release.sh [--minor | --major]

Releases the version after the one in pom.xml:
  (no option)  raises the last number:   1.2.3 -> 1.2.4
  --minor      raises the middle number: 1.2.3 -> 1.3.0
  --major      raises the first number:  1.2.3 -> 2.0.0

A version in pom.xml that has no GitHub release yet is released as it is.
EOF
}

# Prints the version after $1; $2 is the number to raise: major, minor or patch
next_version() {
    [[ "$1" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]] || fail "can't raise the version '$1', it is not like 1.2.3"
    local major=$((10#${BASH_REMATCH[1]})) minor=$((10#${BASH_REMATCH[2]})) patch=$((10#${BASH_REMATCH[3]}))
    case "$2" in
        major) echo "$((major + 1)).0.0" ;;
        minor) echo "$major.$((minor + 1)).0" ;;
        *) echo "$major.$minor.$((patch + 1))" ;;
    esac
}

# Prints the section of CHANGELOG.md under the heading "## $1"
changelog_section() {
    awk -v heading="## $1" '/^## /{found = ($0 == heading); next} found' CHANGELOG.md
}

# Writes file $1 to $1.new with $3 in place of the first line that is $2, keeping the indentation
replace_line() {
    awk -v old="$2" -v new="$3" '
        {
            text = $0
            sub(/^[ \t]+/, "", text)
            if (!done && text == old) {
                $0 = substr($0, 1, length($0) - length(text)) new
                done = 1
            }
            print
        }
        END { exit !done }' "$1" > "$1.new" || fail "$1 has no line '$2'"
}

# Succeeds if GitHub has a release for the tag $1
has_release() {
    local answer
    if answer=$(gh api "repos/$repo/releases/tags/$1" --silent 2>&1); then
        return 0
    fi
    [[ "$answer" == *"HTTP 404"* ]] || fail "could not ask GitHub for the release $1: $answer"
    return 1
}

part=""
for argument in "$@"; do
    case "$argument" in
        --minor | --major)
            [[ -z "$part" ]] || fail "give only one of --minor and --major"
            part="${argument#--}"
            ;;
        -h | --help)
            usage
            exit 0
            ;;
        *) fail "unknown option '$argument', see --help" ;;
    esac
done

current=$(mvn -B -q help:evaluate -Dexpression=project.version -DforceStdout) \
    || fail "Maven could not read the version in pom.xml: $current"
[[ "$current" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "the version '$current' in pom.xml is not like 1.2.3"

# Check everything before changing or publishing anything
[[ -z "$(git status --porcelain)" ]] || fail "there are uncommitted changes"
branch=$(git symbolic-ref -q --short HEAD) || fail "no branch is checked out"
[[ "$(git ls-remote origin "refs/heads/$branch" | cut -f1)" == "$(git rev-parse HEAD)" ]] \
    || fail "$branch is not pushed to origin"

command -v gh > /dev/null || fail "the GitHub CLI (gh) is not installed"
if ! gh auth status --hostname github.com > /dev/null 2>&1; then
    echo "Not logged in to GitHub, starting the login"
    gh auth login --hostname github.com || fail "GitHub login failed"
fi

if has_release "exp4j-$current"; then
    version=$(next_version "$current" "${part:-patch}")
    [[ -n "$(changelog_section Unreleased)" ]] || fail "CHANGELOG.md has no changes under '## Unreleased'"
    remote_tag=$(git ls-remote origin "refs/tags/exp4j-$version") || fail "could not ask origin for its tags"
    [[ -z "$(git tag -l "exp4j-$version")$remote_tag" ]] || fail "the tag exp4j-$version already exists"
    echo "Releasing $version, the version after $current"

    # All three files are written before any of them is replaced
    trap 'rm -f "${versioned[@]/%/.new}"' EXIT
    replace_line pom.xml "<version>$current</version>" "<version>$version</version>"
    replace_line README.md "<version>$current</version>" "<version>$version</version>"
    replace_line CHANGELOG.md "## Unreleased" "## $version"
    written=$(mvn -B -q -f pom.xml.new help:evaluate -Dexpression=project.version -DforceStdout) \
        || fail "Maven could not read the new pom.xml: $written"
    [[ "$written" == "$version" ]] \
        || fail "the first '<version>$current</version>' in pom.xml is not the version of the project"
    for file in "${versioned[@]}"; do
        mv "$file.new" "$file"
    done
    git commit -q -m "Release $version" -- "${versioned[@]}" \
        || fail "could not commit; undo with 'git checkout HEAD -- ${versioned[*]}' and run this script again"
    git push -q origin "$branch" || fail "could not push $branch; push it and run this script again without an option"
else
    # Left by an interrupted run, or set by hand
    [[ -z "$part" ]] || fail "$current in pom.xml is not released yet; run this script without --$part to release it"
    version=$current
    echo "Releasing $version from pom.xml, which has no GitHub release yet"
fi

tag="exp4j-$version"
jar="target/exp4j-$version.jar"
central="https://repo1.maven.org/maven2/net/objecthunter/exp4j/$version"
notes=$(changelog_section "$version")
[[ -n "$notes" ]] || fail "CHANGELOG.md has no section '## $version'"
commit=$(git rev-parse HEAD)

# A tag left by an interrupted run is reused if it marks this commit
local_tag=$(git rev-parse -q --verify "refs/tags/$tag" || true)
remote_tag=$(git ls-remote origin "refs/tags/$tag" | cut -f1)
[[ -z "$local_tag" || "$(git rev-parse "$tag^{commit}")" == "$commit" ]] || fail "tag $tag marks another commit"
[[ -z "$remote_tag" || "$remote_tag" == "$local_tag" ]] || fail "origin has a different tag $tag"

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

gh release create "$tag" "$jar" "$jar.asc" --repo "$repo" \
    --verify-tag --title "exp4j $version" --notes "$notes"

echo "Released $version:"
echo "  https://central.sonatype.com/artifact/net.objecthunter/exp4j/$version"
echo "  https://github.com/$repo/releases/tag/$tag"
