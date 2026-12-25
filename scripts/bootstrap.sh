#!/usr/bin/env bash
set -euo pipefail

APP_NAME=""
PACKAGE_NAME=""
APPLICATION_ID=""
CORE_MODULE="core"
ARTIFACT_PREFIX=""
ROOT_NAME=""

usage() {
    cat <<'EOF'
Usage: ./scripts/bootstrap.sh --app-name <Name> --package <com.example.app> [options]

Options:
  --app-name <Name>           Display name (e.g. "RoomGrid")
  --package <pkg>             Kotlin/Android namespace (e.g. "com.johnan.floorplan")
  --application-id <id>       Android applicationId (defaults to --package)
  --core-module <module>      JVM core module name (defaults to "core")
  --artifact-prefix <prefix>  Debug APK artifact prefix (defaults to "<slug>-debug")
  --root-name <RootName>      Gradle rootProject.name / Application prefix (defaults to PascalCase of --app-name)
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --app-name)
            APP_NAME="${2:-}"
            shift 2
            ;;
        --package)
            PACKAGE_NAME="${2:-}"
            shift 2
            ;;
        --application-id)
            APPLICATION_ID="${2:-}"
            shift 2
            ;;
        --core-module)
            CORE_MODULE="${2:-}"
            shift 2
            ;;
        --artifact-prefix)
            ARTIFACT_PREFIX="${2:-}"
            shift 2
            ;;
        --root-name)
            ROOT_NAME="${2:-}"
            shift 2
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            echo "Unknown option: $1" >&2
            usage
            exit 1
            ;;
    esac
done

if [[ -z "$APP_NAME" || -z "$PACKAGE_NAME" ]]; then
    echo "Error: --app-name and --package are required." >&2
    usage
    exit 1
fi

if [[ -z "$APPLICATION_ID" ]]; then
    APPLICATION_ID="$PACKAGE_NAME"
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

python3 - "$REPO_ROOT" "$APP_NAME" "$PACKAGE_NAME" "$APPLICATION_ID" "$CORE_MODULE" "$ARTIFACT_PREFIX" "$ROOT_NAME" <<'PY'
import pathlib
import re
import shutil
import sys

repo_root = pathlib.Path(sys.argv[1]).resolve()
app_name = sys.argv[2].strip()
package_name = sys.argv[3].strip()
application_id = sys.argv[4].strip()
core_module = sys.argv[5].strip().lstrip(":")
artifact_prefix_arg = sys.argv[6].strip()
root_name_arg = sys.argv[7].strip()

if not re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", package_name):
    raise SystemExit(f"Invalid --package '{package_name}': expected reverse-DNS identifier")
if not re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", application_id):
    raise SystemExit(f"Invalid --application-id '{application_id}': expected reverse-DNS identifier")
if not re.fullmatch(r"[a-z][a-z0-9-]*", core_module):
    raise SystemExit(f"Invalid --core-module '{core_module}': expected lowercase alphanumeric/hyphen name")

slug = re.sub(r"[^a-z0-9]+", "-", app_name.lower()).strip("-") or "app"
db_slug = re.sub(r"[^a-z0-9]+", "_", app_name.lower()).strip("_") or "app"
artifact_prefix = artifact_prefix_arg or f"{slug}-debug"
if root_name_arg:
    root_name = root_name_arg
else:
    parts = re.split(r"[^A-Za-z0-9]+", app_name)
    root_name = "".join(p[:1].upper() + p[1:] for p in parts if p) or "App"
app_class_name = f"{root_name}Application"

old_pkg = "com.johnan.template"
old_pkg_path = pathlib.Path(*old_pkg.split("."))
new_pkg_path = pathlib.Path(*package_name.split("."))

# 1. Rename :core directory if requested
if core_module != "core":
    old_core_dir = repo_root / "core"
    new_core_dir = repo_root / core_module
    if new_core_dir.exists():
        raise SystemExit(f"Target core module directory already exists: {new_core_dir}")
    if old_core_dir.exists():
        shutil.move(str(old_core_dir), str(new_core_dir))

# 2. Relocate package directories in core and app
def move_package_tree(base_src_dir: pathlib.Path):
    old_dir = base_src_dir / old_pkg_path
    new_dir = base_src_dir / new_pkg_path
    if not old_dir.exists() or old_dir == new_dir:
        return
    new_dir.parent.mkdir(parents=True, exist_ok=True)
    # Move via temp directory in case new_dir is a parent/child of old_dir
    tmp_dir = repo_root / ".bootstrap_tmp_pkg"
    if tmp_dir.exists():
        shutil.rmtree(tmp_dir)
    shutil.move(str(old_dir), str(tmp_dir))
    # Prune empty ancestor dirs inside base_src_dir
    cur = old_dir.parent
    while cur != base_src_dir and cur.exists():
        try:
            cur.rmdir()
        except OSError:
            break
        cur = cur.parent
    new_dir.parent.mkdir(parents=True, exist_ok=True)
    shutil.move(str(tmp_dir), str(new_dir))

for rel in [
    pathlib.Path(core_module) / "src" / "main" / "kotlin",
    pathlib.Path(core_module) / "src" / "test" / "kotlin",
    pathlib.Path("app") / "src" / "main" / "java",
    pathlib.Path("app") / "src" / "test" / "java",
]:
    move_package_tree(repo_root / rel)

# 3. Rename TemplateApplication.kt
app_main_java = repo_root / "app" / "src" / "main" / "java" / new_pkg_path
old_app_file = app_main_java / "TemplateApplication.kt"
new_app_file = app_main_java / f"{app_class_name}.kt"
if old_app_file.exists() and old_app_file != new_app_file:
    shutil.move(str(old_app_file), str(new_app_file))

# 4. Remove stale template Room schemas so KSP exports fresh schemas
old_schema_dir = repo_root / "app" / "schemas" / f"{old_pkg}.data.local.AppDatabase"
if old_schema_dir.exists():
    shutil.rmtree(old_schema_dir)

# 5. Perform deterministic text replacements across repository files
skip_dirs = {".git", ".gradle", "build"}
text_extensions = {
    ".kt", ".kts", ".xml", ".yml", ".yaml", ".toml", ".pro", ".txt", ".md", ".properties", ".json"
}

for path in repo_root.rglob("*"):
    if not path.is_file():
        continue
    if any(part in skip_dirs for part in path.relative_to(repo_root).parts):
        continue
    if path == pathlib.Path(__file__).resolve() or path.name == "bootstrap.sh":
        continue
    if path.suffix.lower() not in text_extensions:
        continue

    try:
        original = path.read_text(encoding="utf-8")
    except UnicodeDecodeError:
        continue

    updated = original
    # Specific applicationId / Play package_name occurrences before generic package replacement
    updated = updated.replace(f"{old_pkg}.debug", f"{application_id}.debug")
    updated = updated.replace(f'applicationId = "{old_pkg}"', f'applicationId = "{application_id}"')
    updated = updated.replace(f"package_name: {old_pkg}", f"package_name: {application_id}")

    # Package / namespace / imports / proguard
    updated = updated.replace(old_pkg, package_name)

    # Application class, project/app names, db name, artifact prefix
    updated = updated.replace("TemplateApplication", app_class_name)
    updated = updated.replace('rootProject.name = "AndroidAppTemplate"', f'rootProject.name = "{root_name}"')
    updated = updated.replace("AndroidAppTemplate", app_name)
    updated = updated.replace("template-debug", artifact_prefix)
    updated = updated.replace("template.db", f"{db_slug}.db")

    # Core module references
    if core_module != "core":
        updated = updated.replace('include(":core")', f'include(":{core_module}")')
        updated = updated.replace('project(":core")', f'project(":{core_module}")')
        updated = updated.replace(":core:", f":{core_module}:")

    if updated != original:
        path.write_text(updated, encoding="utf-8")

print(f"Bootstrapped '{app_name}' (package={package_name}, applicationId={application_id}, core=:{core_module})")
PY
