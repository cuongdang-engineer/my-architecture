#!/usr/bin/env bash
set -euo pipefail

usage() {
    echo "Usage: $0 <lab-name> [parent-dir] [package]" >&2
    echo "  lab-name    lower case letters, digits and hyphens, e.g. rate-limiter" >&2
    echo "  parent-dir  where to create the lab (default: current directory)" >&2
    echo "  package     Java package (default: com.example.<lab-name without hyphens>)" >&2
    exit 1
}

fail() {
    echo "Error: $1" >&2
    exit 1
}

[[ $# -ge 1 && $# -le 3 ]] || usage
[[ $1 != -h && $1 != --help ]] || usage

lab_name=$1
parent_dir=${2:-$PWD}
package_name=${3:-com.example.${lab_name//-/}}
template_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/template"

[[ $lab_name =~ ^[a-z][a-z0-9]*(-[a-z0-9]+)*$ ]] || fail "invalid lab name: $lab_name"
[[ $package_name =~ ^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$ ]] || fail "invalid package: $package_name"

java_keywords=" abstract assert boolean break byte case catch char class const continue default do double else enum extends false final finally float for goto if implements import instanceof int interface long native new null package private protected public return short static strictfp super switch synchronized this throw throws transient true try void volatile while "
IFS=. read -ra package_segments <<< "$package_name"
for segment in "${package_segments[@]}"; do
    [[ $java_keywords != *" $segment "* ]] || fail "package segment is a Java keyword: $segment"
done

[[ -d $template_dir ]] || fail "template not found: $template_dir"
[[ -d $parent_dir ]] || fail "parent directory not found: $parent_dir"
parent_dir="$(cd "$parent_dir" && pwd)"
target_dir="$parent_dir/$lab_name"
[[ ! -e $target_dir ]] || fail "already exists: $target_dir"
[[ $target_dir/ != "$template_dir"/* ]] || fail "cannot create a lab inside the template"

mkdir "$target_dir"
tar -C "$template_dir" \
    --exclude=.gradle --exclude=build --exclude=bin --exclude=out \
    --exclude=.idea --exclude='*.iml' --exclude=.DS_Store \
    -cf - . | tar -C "$target_dir" -xf -

while IFS= read -r -d '' base_dir; do
    java_dir=${base_dir%/com/example/lab}
    staging_dir="$(mktemp -d)"
    mv "$base_dir"/* "$staging_dir/"
    rmdir "$base_dir" "$java_dir/com/example" "$java_dir/com"
    mkdir -p "$java_dir/${package_name//.//}"
    mv "$staging_dir"/* "$java_dir/${package_name//.//}/"
    rmdir "$staging_dir"
done < <(find "$target_dir" -type d -path '*/java/com/example/lab' -print0)

while IFS= read -r -d '' file; do
    PACKAGE_NAME=$package_name LAB_NAME=$lab_name \
        perl -pi -e 's/com\.example\.lab\b/$ENV{PACKAGE_NAME}/g; s/\blab-template\b/$ENV{LAB_NAME}/g' "$file"
done < <(find "$target_dir" -type f \( -name '*.java' -o -name '*.gradle' -o -name '*.yml' -o -name '*.md' \) -print0)

chmod +x "$target_dir/gradlew"

if ! git -C "$parent_dir" rev-parse --is-inside-work-tree > /dev/null 2>&1; then
    git init -q -b main "$target_dir"
fi

echo "Created $target_dir (package $package_name)"
echo "Next: cd $target_dir && ./gradlew test"
