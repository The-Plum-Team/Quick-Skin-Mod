#!/usr/bin/env python3
"""Validate and expose the checked-in Quick Skin release matrix.

The output for ``--kind`` is deliberately a compact, single-line GitHub Actions
matrix.  CI can safely assign it to a step output without maintaining a second
copy of the supported versions.
"""

from __future__ import annotations

import argparse
import copy
import json
import os
import re
import stat
import sys
import tempfile
from pathlib import Path
from typing import Any

REPO = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(REPO / "e2e"))

from scenario_contract import (  # noqa: E402
    ScenarioContract,
    ScenarioContractError,
    default_contract,
)


REQUIRED_RUNTIME_FIELDS = {
    "artifact_node",
    "runtime_version",
    "loader",
    "jar_sha256",
    "port",
    "java",
    "loader_version",
    "installer",
    "scheduled_anchor",
    "pr_anchor",
}

KNOWN_LOADERS = {"fabric", "forge", "neoforge"}
KNOWN_COMPATIBILITY_PATCHES = {"neoforge-26.1-break-event-v1"}
# A schema-3 artifact may stop needing Architectury API (ADR 0020). Its metadata then declares no
# such dependency, and its runtime row names Architectury only where the build still compiles
# against it: Forge's network bridge, which uses Architectury when another mod installed it.
ARCHITECTURY_COMPILE_ONLY_LOADERS = {"forge"}
MODRINTH_VERSION_NUMBER_LIMIT = 32
LOADER_DISPLAY_NAMES = {
    "fabric": "Fabric",
    "forge": "Forge",
    "neoforge": "NeoForge",
}
VERSIONED_PROPERTY_PREFIXES = (
    "minecraft_version_",
    "java_version_",
    "architectury_api_version_",
    "fabric_loader_version_",
    "fabric_api_version_",
    "forge_version_",
    "neoforge_version_",
)


class MatrixError(ValueError):
    pass


LEGACY_E2E_POLICY_FIELDS = frozenset(
    {"scheduled_scenarios", "pr_scenarios"}
)
PLAYER_ARMOR_STANDS_MOD_ID = "pas"


def normalize_legacy_e2e_policy(data: dict[str, Any]) -> dict[str, Any]:
    """Return a deep copy stripped only of matrix-owned legacy E2E policy."""

    if not isinstance(data, dict):
        raise MatrixError("release matrix root must be an object")
    normalized = copy.deepcopy(data)
    for field in LEGACY_E2E_POLICY_FIELDS:
        normalized.pop(field, None)
    runtimes = normalized.get("runtimes")
    if isinstance(runtimes, list):
        for runtime in runtimes:
            if isinstance(runtime, dict):
                runtime.pop("scenario", None)
    return normalized


def retire_player_armor_stands_metadata(data: dict[str, Any]) -> dict[str, Any]:
    """Return a deep copy without the retired Player Armor Stands suggestion.

    Version branches intentionally keep their own loader metadata during a
    semantic port.  This explicit migration removes only the obsolete optional
    dependency while preserving every other branch-specific suggestion.
    """

    if not isinstance(data, dict):
        raise MatrixError("release matrix root must be an object")
    normalized = copy.deepcopy(data)
    artifacts = normalized.get("artifacts")
    if isinstance(artifacts, list):
        for artifact in artifacts:
            if not isinstance(artifact, dict):
                continue
            metadata = artifact.get("metadata")
            if not isinstance(metadata, dict) or "suggests" not in metadata:
                continue
            suggestions = metadata["suggests"]
            if not isinstance(suggestions, dict):
                raise MatrixError("artifact metadata.suggests must be an object")
            suggestions.pop(PLAYER_ARMOR_STANDS_MOD_ID, None)
            if not suggestions:
                metadata.pop("suggests")
    return normalized


def write_matrix_atomic(path: Path, data: dict[str, Any]) -> None:
    """Atomically replace one matrix with deterministic validated JSON."""

    destination = path.resolve()
    try:
        mode = stat.S_IMODE(destination.stat().st_mode)
        with tempfile.NamedTemporaryFile(
            mode="w",
            encoding="utf-8",
            dir=destination.parent,
            prefix=f".{destination.name}.",
            suffix=".tmp",
            delete=False,
        ) as handle:
            temporary = Path(handle.name)
            json.dump(data, handle, indent=2, ensure_ascii=False)
            handle.write("\n")
            handle.flush()
            os.fsync(handle.fileno())
        os.chmod(temporary, mode)
        os.replace(temporary, destination)
    except OSError as exc:
        if "temporary" in locals():
            temporary.unlink(missing_ok=True)
        raise MatrixError(f"cannot atomically write release matrix {path}: {exc}") from exc


def read_matrix_data(path: Path) -> dict[str, Any]:
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise MatrixError(f"cannot read release matrix {path}: {exc}") from exc
    if not isinstance(data, dict):
        raise MatrixError("release matrix root must be an object")
    return data


def validate_matrix_file(path: Path, data: dict[str, Any]) -> None:
    validate_matrix(data)
    validate_build_properties(path, data)
    validate_source_roots(path, data)


def load_matrix(path: Path) -> dict[str, Any]:
    data = read_matrix_data(path)
    validate_matrix_file(path, data)
    return data


def read_properties(path: Path) -> dict[str, str]:
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError as exc:
        raise MatrixError(f"cannot read build properties {path}: {exc}") from exc
    properties: dict[str, str] = {}
    for raw in lines:
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        if key.strip() in properties:
            raise MatrixError(f"duplicate Gradle property {key.strip()}")
        properties[key.strip()] = value.strip()
    return properties


def architectury_required(data: dict[str, Any], artifact: dict[str, Any]) -> bool:
    """Whether the artifact needs Architectury API installed beside it.

    Every schema-2 artifact does. A schema-3 artifact does exactly when its metadata declares
    the dependency; otherwise its runtime row's ``architectury``, if any, is compile-only.
    """

    return data.get("schema_version") == 2 or "architectury" in artifact["metadata"]


def validate_build_property_values(
    data: dict[str, Any], properties: dict[str, str]
) -> None:
    runtimes = {row["artifact_node"]: row for row in data["runtimes"]}
    versions: dict[str, dict[str, Any]] = {}
    for artifact in data["artifacts"]:
        version = artifact["artifact_version"]
        version_info = versions.setdefault(version, {"java": artifact["java"]})
        if version_info["java"] != artifact["java"]:
            raise MatrixError(f"release lanes disagree on Java for Minecraft {version}")

        suffix = version.replace(".", "_")
        runtime = runtimes[artifact["artifact_node"]]
        expected_properties: dict[str, Any] = {}
        if "architectury" in runtime:
            expected_properties[f"architectury_api_version_{suffix}"] = (
                runtime["architectury"]["version"]
            )
        if artifact["loader"] == "fabric":
            expected_properties.update(
                {
                    f"fabric_loader_version_{suffix}": runtime["loader_version"],
                    f"fabric_api_version_{suffix}": runtime["fabric_api"],
                }
            )
        elif artifact["loader"] in {"forge", "neoforge"}:
            expected_properties[
                f"{artifact['loader']}_version_{suffix}"
            ] = runtime["loader_version"]
        else:
            raise MatrixError(f"unsupported artifact loader {artifact['loader']!r}")
        for key, expected in expected_properties.items():
            if properties.get(key) != str(expected):
                raise MatrixError(
                    f"Gradle property {key}={properties.get(key)!r} disagrees with matrix {expected!r}"
                )

    for version, version_info in versions.items():
        suffix = version.replace(".", "_")
        expected = {
            f"minecraft_version_{suffix}": version,
            f"java_version_{suffix}": str(version_info["java"]),
        }
        for key, value in expected.items():
            if properties.get(key) != value:
                raise MatrixError(
                    f"Gradle property {key}={properties.get(key)!r} disagrees with matrix {value!r}"
                )

    supported_suffixes = {version.replace(".", "_") for version in versions}
    compiled_suffixes = {
        runtimes[artifact["artifact_node"]]["runtime_version"].replace(".", "_")
        for artifact in data["artifacts"]
        if "architectury" in runtimes[artifact["artifact_node"]]
    }
    for key in properties:
        suffix = key.removeprefix("architectury_api_version_")
        if key != suffix and suffix in supported_suffixes and suffix not in compiled_suffixes:
            raise MatrixError(
                f"Gradle property {key} names Architectury for a version no build compiles "
                "against it"
            )
    for key in properties:
        for prefix in VERSIONED_PROPERTY_PREFIXES:
            if key.startswith(prefix) and key.removeprefix(prefix) not in supported_suffixes:
                raise MatrixError(
                    f"Gradle property {key} belongs to no supported Minecraft version"
                )
            if key.startswith(prefix):
                break


def validate_build_properties(matrix_path: Path, data: dict[str, Any]) -> None:
    properties = read_properties(matrix_path.resolve().parents[1] / "gradle.properties")
    validate_build_property_values(data, properties)


def load_matrix_snapshot(matrix_path: Path, properties_path: Path) -> dict[str, Any]:
    """Validate inert matrix/property bytes without requiring a checked-out source tree.

    Snapshot consumers must separately authenticate any source-tree contract they rely on.
    This mode keeps the complete matrix and Gradle-property validation while deliberately
    omitting the checkout-bound overlay inventory validation performed by ``load_matrix``.
    """

    data = read_matrix_data(matrix_path)
    validate_matrix(data)
    validate_build_property_values(data, read_properties(properties_path))
    return data


def validate_source_roots(matrix_path: Path, data: dict[str, Any]) -> None:
    """Validate authored source ownership and matrix-routed API-family overlays.

    Shared modules may own a subset of the common overlays. Loader implementations
    are mutually exclusive artifacts; shared modules coexist in every assembly.
    Historical schema-2 snapshots without a module registry retain their old contract.
    """
    repository = matrix_path.resolve().parents[1]
    overlays = data["source_overlays"]
    source_specs = {
        module: (set(routes.values()), True) for module, routes in overlays.items()
    }
    graph_path = repository / "architecture" / "modules.json"
    if graph_path.exists() or graph_path.is_symlink() or data["schema_version"] == 3:
        # Import the executing validator, never Python from the inspected checkout.
        # Older protected snapshots can still validate schema 2 without this package.
        sys.path.insert(0, str(REPO / "scripts" / "architecture"))
        try:
            from module_graph import ModuleGraphError, load_graph
        except ImportError as exc:
            raise MatrixError("module source validation requires the module graph reader") from exc
        try:
            graph = load_graph(repository)
        except ModuleGraphError as exc:
            raise MatrixError(f"invalid source module graph: {exc}") from exc
        for definition in graph.modules:
            if definition.path not in source_specs:
                expected = (set(overlays["common"].values())
                            if definition.kind == "minecraft" else set())
                source_specs[definition.path] = (expected, False)

    def source_files(path: Path) -> tuple[Path, ...]:
        if path.is_symlink() or path.resolve() != path:
            raise MatrixError(f"source roots must not resolve through symbolic links: {path}")
        if not path.exists():
            return ()
        if not path.is_dir():
            raise MatrixError(f"source root must be a directory: {path}")
        children = tuple(sorted(path.rglob("*")))
        if any(child.is_symlink() or child.resolve() != child for child in children):
            raise MatrixError(f"source files must not resolve through symbolic links: {path}")
        return tuple(child for child in children if child.is_file())

    owners_by_class: dict[str, dict[str, list[str]]] = {}
    for module, (expected, required) in source_specs.items():
        source_root = repository / module / "src"
        if source_root.is_symlink() or source_root.resolve() != source_root:
            raise MatrixError(f"source roots must not resolve through symbolic links: {source_root}")
        actual = {
            path.name
            for path in source_root.glob("legacy*")
            if source_files(path)
        }
        if (required and actual != expected) or actual - expected:
            raise MatrixError(
                f"{module} overlay roots disagree with matrix: "
                f"expected {sorted(expected)}, found {sorted(actual)}"
            )

        retired_snapshots = [
            path for path in source_root.glob("v*")
            if source_files(path)
        ]
        if retired_snapshots:
            raise MatrixError(
                f"retired {module} version snapshots remain: "
                f"{[path.name for path in retired_snapshots]}"
            )

        live_java_roots = [source_root / "main" / "java"] + [
            source_root / overlay / "java" for overlay in sorted(actual)
        ]
        locations_by_class: dict[str, list[str]] = {}
        for java_root in live_java_roots:
            for source in source_files(java_root):
                if source.suffix != ".java":
                    continue
                relative = source.relative_to(java_root).as_posix()
                locations_by_class.setdefault(relative, []).append(
                    source.relative_to(repository).as_posix()
                )
        for relative, locations in locations_by_class.items():
            owners_by_class.setdefault(relative, {})[module] = locations
        duplicated = {
            relative: locations
            for relative, locations in locations_by_class.items()
            if data["schema_version"] == 2 and len(locations) > 2
        }
        if duplicated:
            details = "; ".join(
                f"{relative}: {locations}"
                for relative, locations in sorted(duplicated.items())
            )
            raise MatrixError(
                f"{module} live Java classes exceed the two-copy overlay limit: {details}"
            )

    for relative, owners in sorted(owners_by_class.items()):
        shared = set(owners) - KNOWN_LOADERS
        if len(shared) > 1 or shared and len(owners) > 1:
            raise MatrixError(
                f"Java class has multiple owners in an assembled JAR: {relative}: {owners}"
            )


def validate_matrix(
    data: dict[str, Any],
    contract: ScenarioContract | None = None,
) -> None:
    try:
        scenario_contract = contract or default_contract()
    except ScenarioContractError as exc:
        raise MatrixError(f"invalid packaged E2E scenario contract: {exc}") from exc
    schema = data.get("schema_version")
    if type(schema) is not int or schema not in (2, 3):
        raise MatrixError("release matrix schema_version must be 2 or 3")
    legacy_fields = set(data) & LEGACY_E2E_POLICY_FIELDS
    if legacy_fields:
        raise MatrixError(
            "release matrix contains legacy E2E policy fields "
            f"{sorted(legacy_fields)}; normalize them before validation"
        )

    lane_count = data.get("lane_count")
    if isinstance(lane_count, bool) or not isinstance(lane_count, int) or lane_count <= 0:
        raise MatrixError("release matrix lane_count must be a positive integer")
    artifacts = data.get("artifacts")
    runtimes = data.get("runtimes")
    if not isinstance(artifacts, list) or len(artifacts) != lane_count:
        raise MatrixError(
            f"release matrix must contain lane_count={lane_count} artifacts"
        )
    if not isinstance(runtimes, list) or len(runtimes) != lane_count:
        raise MatrixError(
            f"release matrix must contain lane_count={lane_count} runtime rows"
        )
    project = data.get("project", {})
    if not isinstance(project, dict):
        raise MatrixError("release matrix project must be an object")
    for key in (
        "name",
        "mod_id",
        "description",
        "homepage",
        "sources",
        "issues",
        "license",
        "release_branch",
    ):
        if not isinstance(project.get(key), str) or not project[key].strip():
            raise MatrixError(f"project.{key} must be a non-empty string")
    if not isinstance(project.get("modrinth_id"), str) or not project["modrinth_id"].strip():
        raise MatrixError("project.modrinth_id must be a non-empty string")
    if (
        isinstance(project.get("curseforge_id"), bool)
        or not isinstance(project.get("curseforge_id"), int)
        or project["curseforge_id"] <= 0
    ):
        raise MatrixError("project.curseforge_id must be a positive integer")
    installers = data.get("installers", {})
    if not isinstance(installers, dict) or not installers:
        raise MatrixError("release matrix must lock runtime installers")
    for key, installer in installers.items():
        if not isinstance(installer, dict):
            raise MatrixError(f"installer {key} must be an object")
        if not str(installer.get("url", "")).startswith("https://"):
            raise MatrixError(f"installer {key} must use an HTTPS URL")
        if not re_full_sha256(installer.get("sha256")):
            raise MatrixError(f"installer {key} has invalid SHA-256")

    artifact_by_node: dict[str, dict[str, Any]] = {}
    loader_counts = {loader: 0 for loader in KNOWN_LOADERS}
    for artifact in artifacts:
        if not isinstance(artifact, dict):
            raise MatrixError("every artifact row must be an object")
        required = {
            "artifact_node",
            "artifact_version",
            "loader",
            "java",
            "no_remap",
            "metadata_range",
            "gradle_task",
            "harness_task",
            "jar",
            "harness_jar",
            "game_versions",
            "metadata",
        }
        missing = required - artifact.keys()
        if missing:
            raise MatrixError(
                f"artifact {artifact.get('artifact_node', '<unknown>')} missing {sorted(missing)}"
            )
        for key in (
            "artifact_node",
            "artifact_version",
            "loader",
            "metadata_range",
            "gradle_task",
            "harness_task",
            "jar",
            "harness_jar",
        ):
            if not isinstance(artifact[key], str) or not artifact[key]:
                raise MatrixError(f"artifact field {key} must be a non-empty string")
        if not isinstance(artifact["metadata"], dict):
            raise MatrixError(f"artifact {artifact['artifact_node']} metadata must be an object")
        node = artifact["artifact_node"]
        if node in artifact_by_node:
            raise MatrixError(f"duplicate artifact_node {node}")
        artifact_by_node[node] = artifact
        loader = artifact["loader"]
        if loader not in KNOWN_LOADERS:
            raise MatrixError(f"unsupported artifact loader {loader!r}")
        loader_counts[loader] += 1
        version = artifact["artifact_version"]
        if node != f"{loader}-{version}":
            raise MatrixError(f"artifact node {node} does not match {loader} {version}")
        task_prefix = f":{loader}:{version}:"
        no_remap = artifact["no_remap"]
        if not isinstance(no_remap, bool):
            raise MatrixError(f"artifact {node} no_remap must be a boolean")
        production_task = "shadowJar" if no_remap else "remapJar"
        harness_task = "e2eHarnessJar" if no_remap else "remapE2EHarnessJar"
        if artifact["gradle_task"] != f"{task_prefix}{production_task}":
            raise MatrixError(
                f"artifact {node} Gradle task must be {task_prefix}{production_task}"
            )
        if artifact["harness_task"] != f"{task_prefix}{harness_task}":
            raise MatrixError(
                f"artifact {node} harness task must be {task_prefix}{harness_task}"
            )
        java = artifact["java"]
        if isinstance(java, bool) or not isinstance(java, int) or java < 17:
            raise MatrixError(f"artifact {node} Java must be an integer of at least 17")
        for key in ("jar", "harness_jar"):
            value = artifact[key].replace("\\", "/")
            if value.startswith("/") or ".." in Path(value).parts:
                raise MatrixError(f"artifact {node} has unsafe {key}: {value}")
            if "/src/v" in f"/{value}" or ".migration-archive" in value:
                raise MatrixError(f"artifact {node} points into excluded source history")
            if f"/{version}/" not in f"/{value}" or f" - {version}-" not in Path(value).name:
                raise MatrixError(f"artifact {node} {key} does not encode its exact version")
        versions = artifact["game_versions"]
        if versions != [artifact["artifact_version"]]:
            raise MatrixError(f"artifact {node} must advertise only its exact build version")

    active_loaders = {loader for loader, count in loader_counts.items() if count}
    unit_test_version = data.get("unit_test_version")
    artifact_versions = {artifact["artifact_version"] for artifact in artifacts}
    if not isinstance(unit_test_version, str) or unit_test_version not in artifact_versions:
        raise MatrixError("unit_test_version must select a supported release version")

    release_branch = project["release_branch"]
    if schema == 3:
        if release_branch != "master":
            raise MatrixError("unified matrices must use master as their shared release source")
    else:
        branch_match = re.fullmatch(
            r"((?:fabric|forge|neoforge)(?:-and-(?:fabric|forge|neoforge))+)-([0-9]+(?:\.[0-9]+)+)",
            release_branch,
        )
        if branch_match is None:
            raise MatrixError("project.release_branch must use the release-branch naming contract")
        branch_loaders = set(branch_match.group(1).split("-and-"))
        if branch_loaders != active_loaders:
            raise MatrixError("project.release_branch loaders disagree with active artifacts")
        if branch_match.group(2) not in artifact_versions:
            raise MatrixError("project.release_branch version is absent from active artifacts")

    source_overlays = data.get("source_overlays")
    expected_source_modules = {"common", *active_loaders}
    if not isinstance(source_overlays, dict) or set(source_overlays) != expected_source_modules:
        raise MatrixError(
            "source_overlays must define common and every active loader exactly once"
        )
    for module, routes in source_overlays.items():
        if not isinstance(routes, dict):
            raise MatrixError(f"source_overlays.{module} must be an object")
        allowed_versions = (
            artifact_versions
            if module == "common"
            else {
                artifact["artifact_version"]
                for artifact in artifacts
                if artifact["loader"] == module
            }
        )
        unknown = set(routes) - allowed_versions
        if unknown:
            raise MatrixError(
                f"source_overlays.{module} names unsupported versions {sorted(unknown)}"
            )
        values = list(routes.values())
        if not all(
            isinstance(value, str) and re.fullmatch(r"legacy[0-9A-Za-z_]+", value)
            for value in values
        ):
            raise MatrixError(f"source_overlays.{module} values must name legacy* roots")
        if schema == 2 and len(values) != len(set(values)):
            raise MatrixError(f"source_overlays.{module} reuses an overlay root")

    version_policies: dict[str, tuple[int, bool]] = {}
    for artifact in artifacts:
        version = artifact["artifact_version"]
        policy = (artifact["java"], artifact["no_remap"])
        previous = version_policies.setdefault(version, policy)
        if previous != policy:
            raise MatrixError(
                f"release lanes disagree on Java/no_remap policy for Minecraft {version}"
            )

    seen_runtime_keys: set[tuple[str, str]] = set()
    runtime_nodes: set[str] = set()
    pr_anchor_loaders: set[str] = set()
    for runtime in runtimes:
        if not isinstance(runtime, dict):
            raise MatrixError("every runtime row must be an object")
        if "scenario" in runtime:
            raise MatrixError(
                "runtime rows must not own E2E scenario policy; normalize "
                "the legacy scenario field"
            )
        required = REQUIRED_RUNTIME_FIELDS | ({"architectury"} if schema == 2 else set())
        missing = required - runtime.keys()
        if missing:
            raise MatrixError(f"runtime row missing {sorted(missing)}: {runtime}")
        for key in ("artifact_node", "runtime_version", "loader", "loader_version", "installer"):
            if not isinstance(runtime[key], str) or not runtime[key]:
                raise MatrixError(f"runtime field {key} must be a non-empty string")
        node = runtime["artifact_node"]
        artifact = artifact_by_node.get(node)
        if artifact is None:
            raise MatrixError(f"runtime row refers to unknown artifact {node}")
        if runtime["loader"] != artifact["loader"]:
            raise MatrixError(f"runtime loader disagrees with artifact {node}")
        if runtime["runtime_version"] != artifact["artifact_version"]:
            raise MatrixError(f"runtime {node} must match its exact artifact version")
        if runtime["java"] != artifact["java"]:
            raise MatrixError(f"runtime Java disagrees with artifact {node}")
        if not isinstance(runtime["loader_version"], str) or not runtime["loader_version"]:
            raise MatrixError(f"runtime {node} must lock a loader version")
        if runtime["jar_sha256"] != "from:artifact-manifest":
            raise MatrixError(f"runtime {node}/{runtime['runtime_version']} must bind the build hash")
        if isinstance(runtime["port"], bool) or runtime["port"] != 0:
            raise MatrixError("checked-in runtime ports must be 0 (allocated per isolated profile)")
        if runtime["installer"] not in installers:
            raise MatrixError(f"runtime {node}/{runtime['runtime_version']} has no locked installer")
        expected_installer = (
            "fabric-1.1.0"
            if runtime["loader"] == "fabric"
            else f"{runtime['loader']}-{runtime['loader_version']}"
        )
        if runtime["installer"] != expected_installer:
            raise MatrixError(f"runtime {node} installer disagrees with its loader version")
        if runtime["loader"] == "fabric":
            if not isinstance(runtime.get("fabric_api"), str) or not runtime["fabric_api"]:
                raise MatrixError(f"Fabric runtime {node} must lock Fabric API")
        elif "fabric_api" in runtime:
            raise MatrixError(f"non-Fabric runtime {node} must not declare Fabric API")
        if "architectury" in runtime:
            architectury = runtime["architectury"]
            if (
                not isinstance(architectury, dict)
                or architectury.get("kind") != "maven"
                or not isinstance(architectury.get("version"), str)
                or not architectury["version"]
            ):
                raise MatrixError(f"runtime {node} must use a locked Maven Architectury version")
            if set(architectury) - {"kind", "version"}:
                raise MatrixError(f"runtime {node} Architectury has unknown fields")
        compatibility_patch = runtime.get("compatibility_patch")
        if compatibility_patch is not None:
            if (
                not isinstance(compatibility_patch, str)
                or compatibility_patch not in KNOWN_COMPATIBILITY_PATCHES
            ):
                raise MatrixError(
                    f"runtime {node} uses unknown compatibility patch {compatibility_patch!r}"
                )
            if runtime["loader"] != "neoforge":
                raise MatrixError(
                    f"runtime {node} compatibility patches are supported only on NeoForge"
                )
        if runtime.get("scheduled_anchor") is not True:
            raise MatrixError(f"runtime {node} must be a scheduled native anchor")
        if not isinstance(runtime.get("pr_anchor"), bool):
            raise MatrixError(f"runtime {node} pr_anchor must be a boolean")
        if runtime["pr_anchor"]:
            pr_anchor_loaders.add(runtime["loader"])
        key = (node, runtime["runtime_version"])
        if key in seen_runtime_keys:
            raise MatrixError(f"duplicate runtime row {key}")
        seen_runtime_keys.add(key)
        runtime_nodes.add(node)

    if runtime_nodes != set(artifact_by_node):
        raise MatrixError("every supported artifact must have exactly one exact runtime row")
    if pr_anchor_loaders != active_loaders:
        raise MatrixError(
            "PR anchors must cover every active loader; "
            f"got {sorted(pr_anchor_loaders)}"
        )
    used_installers = {row["installer"] for row in runtimes}
    if set(installers) != used_installers:
        raise MatrixError("release matrix contains an installer unused by supported runtimes")

    runtime_by_node = {row["artifact_node"]: row for row in runtimes}
    metadata_files = {
        "fabric": "fabric.mod.json",
        "forge": "META-INF/mods.toml",
        "neoforge": "META-INF/neoforge.mods.toml",
    }
    for node, artifact in artifact_by_node.items():
        loader = artifact["loader"]
        version = artifact["artifact_version"]
        metadata = artifact["metadata"]
        if metadata.get("file") != metadata_files[loader]:
            raise MatrixError(f"artifact {node} has the wrong loader metadata file")
        if not isinstance(metadata.get("loader"), str) or not metadata["loader"]:
            raise MatrixError(f"artifact {node} metadata must declare its loader range")
        if loader == "fabric":
            if "loader_api" in metadata:
                raise MatrixError(f"Fabric artifact {node} must not declare FML loader_api")
            if "pack_format" in metadata or "server_data_pack_format" in metadata:
                raise MatrixError(f"Fabric artifact {node} must not declare FML pack formats")
        elif not isinstance(metadata.get("loader_api"), str) or not metadata["loader_api"]:
            raise MatrixError(f"FML artifact {node} metadata must declare loader_api")
        else:
            for key in ("pack_format", "server_data_pack_format"):
                value = metadata.get(key)
                if isinstance(value, bool) or not isinstance(value, int) or value < 1:
                    raise MatrixError(
                        f"FML artifact {node} metadata.{key} must be a positive integer"
                    )
        if "minecraft" in metadata:
            raise MatrixError(
                f"artifact {node} must declare its Minecraft range only in metadata_range"
            )
        validate_metadata_range(node, loader, version, artifact["metadata_range"])
        runtime = runtime_by_node[node]
        compatibility_patch = runtime.get("compatibility_patch")
        if not architectury_required(data, artifact):
            if "architectury" in runtime and loader not in ARCHITECTURY_COMPILE_ONLY_LOADERS:
                raise MatrixError(
                    f"runtime {node} names Architectury, which its artifact does not need and "
                    "only the Forge build compiles against"
                )
            if compatibility_patch is not None:
                raise MatrixError(
                    f"runtime {node} patches Architectury, which its artifact does not need"
                )
            continue
        if "architectury" not in runtime:
            raise MatrixError(f"artifact {node} declares Architectury its runtime does not lock")
        architectury_version = runtime["architectury"]["version"]
        expected_architectury = (
            f"[{architectury_version}]"
            if compatibility_patch is not None
            else (
                f">={architectury_version}"
                if loader == "fabric"
                else f"[{architectury_version},)"
            )
        )
        if metadata.get("architectury") != expected_architectury:
            raise MatrixError(f"artifact {node} metadata disagrees with its tested Architectury")

    release_scenarios = scenario_contract.scenarios_for_profile("release")
    pr_scenarios = scenario_contract.scenarios_for_profile("pr")
    release_orchestrations = {
        scenario_contract.orchestration_for(scenario).mode
        for scenario in release_scenarios
    }
    pr_orchestrations = {
        scenario_contract.orchestration_for(scenario).mode
        for scenario in pr_scenarios
    }
    if pr_orchestrations != release_orchestrations:
        raise MatrixError(
            "PR execution profile must cover every release E2E orchestration mode"
        )


def re_full_sha256(value: Any) -> bool:
    return isinstance(value, str) and len(value) == 64 and all(c in "0123456789abcdef" for c in value)


def validate_metadata_range(node: str, loader: str, version: str, value: Any) -> None:
    """Validate explicit loader metadata without deriving era-specific upper bounds."""
    if not isinstance(value, str) or not value:
        raise MatrixError(f"artifact {node} metadata_range must be a non-empty string")
    if loader == "fabric":
        if value != f"={version}":
            raise MatrixError(f"artifact {node} metadata_range must be ={version}")
        return

    if not value.startswith("[") or not value.endswith(")") or value.count(",") != 1:
        raise MatrixError(f"artifact {node} has malformed metadata_range {value!r}")
    lower, upper = value[1:-1].split(",", 1)
    if lower != version or not upper:
        raise MatrixError(
            f"artifact {node} metadata_range must start at its exact version {version}"
        )
    try:
        lower_parts = tuple(int(part) for part in lower.split("."))
        upper_parts = tuple(int(part) for part in upper.split("."))
    except ValueError as exc:
        raise MatrixError(f"artifact {node} metadata_range must use numeric versions") from exc
    width = max(len(lower_parts), len(upper_parts))
    padded_lower = lower_parts + (0,) * (width - len(lower_parts))
    padded_upper = upper_parts + (0,) * (width - len(upper_parts))
    if padded_upper <= padded_lower:
        raise MatrixError(f"artifact {node} metadata_range upper bound must exceed {version}")
    expected_upper = (
        lower_parts + (1,)
        if len(lower_parts) == 2
        else lower_parts[:-1] + (lower_parts[-1] + 1,)
    )
    if upper_parts != expected_upper:
        expected = ".".join(str(part) for part in expected_upper)
        raise MatrixError(
            f"artifact {node} metadata_range must end at the immediate patch successor {expected}"
        )


def read_mod_version_from_properties(
    properties_path: Path, data: dict[str, Any]
) -> str:
    key = data["project"]["mod_version_property"]
    properties = read_properties(properties_path)
    if key not in properties:
        raise MatrixError(f"{key} is missing from {properties_path}")
    return properties[key]


def read_mod_version(matrix_path: Path, data: dict[str, Any]) -> str:
    properties_path = matrix_path.resolve().parents[1] / "gradle.properties"
    return read_mod_version_from_properties(properties_path, data)


def select_release_target(data: dict[str, Any], target: str) -> dict[str, Any]:
    """Derive one publication/runtime view without creating another support inventory.

    The caller authenticates the complete matrix and source tree. This inert view retains
    their shared branch; it must not be written over the authoritative matrix file.
    """
    validate_matrix(data)
    if data["schema_version"] != 3:
        raise MatrixError("per-version target selection requires a unified schema-3 matrix")
    artifacts = [row for row in data["artifacts"] if row["artifact_version"] == target]
    if not artifacts:
        raise MatrixError(f"unknown release target {target!r}")
    result = copy.deepcopy(data)
    nodes = {row["artifact_node"] for row in artifacts}
    loaders = {row["loader"] for row in artifacts}
    result["artifacts"] = [row for row in result["artifacts"] if row["artifact_node"] in nodes]
    result["runtimes"] = [row for row in result["runtimes"] if row["artifact_node"] in nodes]
    result["lane_count"] = len(artifacts)
    result["unit_test_version"] = target
    installers = {row["installer"] for row in result["runtimes"]}
    result["installers"] = {key: value for key, value in result["installers"].items() if key in installers}
    result["source_overlays"] = {module: {version: root for version, root in routes.items() if version == target}
                                for module, routes in result["source_overlays"].items()
                                if module == "common" or module in loaders}
    validate_matrix(result)
    return result


def release_id(data: dict[str, Any], mod_version: str, *, target: str | None = None) -> str:
    """Keep unified build bundles distinct from independently published Minecraft targets."""
    versions = sorted(
        {str(row["artifact_version"]) for row in data["artifacts"]},
        key=lambda value: tuple(int(part) for part in value.split(".")),
    )
    if data.get("schema_version") == 3:
        if target is None:
            return f"build-v{mod_version}"
        if target not in versions:
            raise MatrixError(f"unknown release target {target!r}")
        return f"mc{target}-v{mod_version}"
    if target is not None:
        raise MatrixError("per-version release identity requires a unified schema-3 matrix")
    return f"mc{'+'.join(versions)}-v{mod_version}"


def publication_id(data: dict[str, Any], identity: str, artifact: dict[str, Any]) -> str:
    """Name one marketplace file. Modrinth rejects a version number over 32 characters."""
    full = f"{identity}-{artifact['artifact_node']}"
    if data.get("schema_version") != 3 or len(full) <= MODRINTH_VERSION_NUMBER_LIMIT:
        return full
    # A schema-3 identity already names the target, and each target has one artifact per loader.
    # Only names that Modrinth would reject are shortened, so published files keep their identity.
    compact = f"{identity}-{artifact['loader']}"
    if len(compact) > MODRINTH_VERSION_NUMBER_LIMIT:
        raise MatrixError(f"publication identity {compact!r} exceeds Modrinth's version-number limit")
    return compact


def gha_matrix(
    data: dict[str, Any],
    kind: str,
    mod_version: str,
    contract: ScenarioContract | None = None,
) -> dict[str, list[dict[str, Any]]]:
    scenario_contract = contract or default_contract()
    if kind in {"artifacts", "publications"}:
        include = []
        for artifact in data["artifacts"]:
            identity = release_id(data, mod_version,
                target=artifact["artifact_version"] if data.get("schema_version") == 3 else None)
            dependencies = (
                ["architectury-api(required)"] if architectury_required(data, artifact) else []
            )
            if artifact["loader"] == "fabric":
                dependencies.append("fabric-api(required)")
            filename = Path(artifact["jar"].replace("{mod_version}", mod_version)).name
            expanded = {
                "id": artifact["artifact_node"],
                "artifact_node": artifact["artifact_node"],
                "file": f"build/release/files/{filename}",
                "name": (
                    f"Quick-Skin-{artifact['artifact_version']}-v{mod_version} "
                    f"[{LOADER_DISPLAY_NAMES[artifact['loader']]}]"
                ),
                "loader": artifact["loader"],
                "artifact_version": artifact["artifact_version"],
                "game_versions": "\n".join(artifact["game_versions"]),
                "dependencies": "\n".join(dependencies),
                "java": artifact["java"],
                "version": mod_version,
                "modrinth_id": data["project"]["modrinth_id"],
                "curseforge_id": data["project"]["curseforge_id"],
                "release_id": identity,
                "publication_id": publication_id(data, identity, artifact),
            }
            if kind == "artifacts":
                include.append(expanded)
            else:
                for marketplace in ("modrinth", "curseforge"):
                    include.append({
                        **expanded,
                        "id": f"{artifact['artifact_node']}--{marketplace}",
                        "marketplace": marketplace,
                    })
    elif kind in {"runtime", "native-anchors", "pr-anchors"}:
        rows = data["runtimes"]
        if kind == "native-anchors":
            rows = [row for row in rows if row.get("scheduled_anchor")]
        elif kind == "pr-anchors":
            rows = [row for row in rows if row.get("pr_anchor")]
        include = []
        for row in rows:
            expanded = dict(row)
            scope = {
                "runtime": "release-behavior",
                "native-anchors": "scheduled-behavior",
                "pr-anchors": "pr-behavior",
            }[kind]
            expanded["id"] = (
                f"{row['artifact_node']}--{row['runtime_version']}--{scope}"
                .replace(".", "_")
            )
            execution_profile = (
                "pr" if kind == "pr-anchors" else "release"
            )
            expanded["scenarios"] = ",".join(
                scenario_contract.scenarios_for_profile(execution_profile)
            )
            include.append(expanded)
    else:  # pragma: no cover - argparse prevents this
        raise MatrixError(f"unsupported matrix kind {kind}")
    return {"include": include}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--matrix",
        type=Path,
        default=Path("release/release-matrix.json"),
        help="checked-in release matrix",
    )
    parser.add_argument(
        "--matrix-properties",
        type=Path,
        help=(
            "explicit Gradle properties for an inert matrix snapshot; "
            "requires --kind and omits checkout-bound source-root validation"
        ),
    )
    parser.add_argument(
        "--kind",
        choices=("artifacts", "publications", "runtime", "native-anchors", "pr-anchors"),
        help="emit a compact GitHub Actions matrix",
    )
    parser.add_argument(
        "--normalize-e2e-policy",
        action="store_true",
        help="strip only legacy matrix-owned E2E scenario policy",
    )
    parser.add_argument(
        "--retire-player-armor-stands",
        action="store_true",
        help="remove only the retired Player Armor Stands suggestion",
    )
    parser.add_argument(
        "--write",
        action="store_true",
        help="atomically write the normalized matrix back to --matrix",
    )
    parser.add_argument("--pretty", action="store_true", help="pretty-print output")
    parser.add_argument("--target", help="derive rows for one unified-matrix Minecraft target")
    args = parser.parse_args()

    try:
        normalizing = (
            args.normalize_e2e_policy or args.retire_player_armor_stands
        )
        if args.write and not normalizing:
            raise MatrixError("--write requires a normalization option")
        if args.matrix_properties is not None and args.kind is None:
            raise MatrixError("--matrix-properties requires --kind")
        if args.target is not None and (args.kind is None or normalizing):
            raise MatrixError("--target requires --kind and cannot normalize the authoritative matrix")
        if normalizing:
            if args.matrix_properties is not None:
                raise MatrixError(
                    "normalization cannot be combined with --matrix-properties"
                )
            if args.kind is not None:
                raise MatrixError(
                    "normalization cannot be combined with --kind"
                )
            data = read_matrix_data(args.matrix)
            if args.normalize_e2e_policy:
                data = normalize_legacy_e2e_policy(data)
            if args.retire_player_armor_stands:
                data = retire_player_armor_stands_metadata(data)
            validate_matrix_file(args.matrix, data)
            if args.write:
                write_matrix_atomic(args.matrix, data)
            output: Any = None
        else:
            if args.matrix_properties is None:
                data = load_matrix(args.matrix)
                mod_version = read_mod_version(args.matrix, data)
            else:
                data = load_matrix_snapshot(args.matrix, args.matrix_properties)
                mod_version = read_mod_version_from_properties(
                    args.matrix_properties, data
                )
            if args.target is not None:
                data = select_release_target(data, args.target)
            output = (
                gha_matrix(
                    data,
                    args.kind,
                    mod_version,
                )
                if args.kind
                else data
            )
    except MatrixError as exc:
        print(f"release matrix error: {exc}", file=sys.stderr)
        return 2

    if output is None:
        return 0
    if args.pretty:
        print(json.dumps(output, indent=2, sort_keys=True))
    else:
        print(json.dumps(output, separators=(",", ":"), sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
