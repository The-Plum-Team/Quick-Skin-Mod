"""Both shapes of a schema-3 matrix's Architectury dependency (ADR 0020).

An artifact either needs Architectury API installed beside it, as every release up to 5.0.2 did
(its metadata declares the range, its runtime row locks the version), or it does not (no
metadata, and the runtime row names Architectury only where the Forge build compiles against
it). The protected validator accepts both, so the matrix can move from one to the other.
"""

from __future__ import annotations

import copy
import json
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "scripts" / "release"))
sys.path.insert(0, str(ROOT / "e2e"))

import matrix as release_matrix  # noqa: E402
import verify_release  # noqa: E402


def compile_only(data: dict) -> dict:
    """The matrix with no artifact needing Architectury; Forge rows keep it for compiling."""

    data = copy.deepcopy(data)
    for artifact in data["artifacts"]:
        artifact["metadata"].pop("architectury", None)
    for runtime in data["runtimes"]:
        runtime.pop("compatibility_patch", None)
        if runtime["loader"] != "forge":
            runtime.pop("architectury", None)
    return data


class ArchitecturyMatrixShapesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.current = json.loads((ROOT / "release/release-matrix.json").read_text(encoding="utf-8"))
        cls.properties = release_matrix.read_properties(ROOT / "gradle.properties")

    def properties_for(self, data: dict) -> dict[str, str]:
        properties = dict(self.properties)
        compiled = {
            row["runtime_version"].replace(".", "_")
            for row in data["runtimes"]
            if "architectury" in row
        }
        for key in list(properties):
            suffix = key.removeprefix("architectury_api_version_")
            if key != suffix and suffix not in compiled:
                del properties[key]
        return properties

    def test_the_checked_in_shape_stays_valid(self) -> None:
        release_matrix.validate_matrix(self.current)
        release_matrix.validate_build_property_values(self.current, self.properties)
        artifact = self.current["artifacts"][0]
        self.assertTrue(release_matrix.architectury_required(self.current, artifact))

    def test_artifacts_that_do_not_need_architectury_are_valid(self) -> None:
        data = compile_only(self.current)
        release_matrix.validate_matrix(data)
        release_matrix.validate_build_property_values(data, self.properties_for(data))
        for artifact in data["artifacts"]:
            self.assertFalse(release_matrix.architectury_required(data, artifact))
        publications = release_matrix.gha_matrix(data, "publications", "1.2.3")["include"]
        self.assertNotIn("architectury", json.dumps(publications))

    def test_only_forge_keeps_a_compile_only_architectury(self) -> None:
        data = compile_only(self.current)
        row = next(row for row in data["runtimes"] if row["loader"] == "fabric")
        row["architectury"] = {"kind": "maven", "version": "9.2.14"}
        with self.assertRaisesRegex(release_matrix.MatrixError, "only the Forge build compiles"):
            release_matrix.validate_matrix(data)

    def test_a_declared_dependency_needs_its_locked_version(self) -> None:
        data = compile_only(self.current)
        artifact = next(a for a in data["artifacts"] if a["loader"] == "fabric")
        artifact["metadata"]["architectury"] = ">=9.2.14"
        with self.assertRaisesRegex(release_matrix.MatrixError, "does not lock"):
            release_matrix.validate_matrix(data)

    def test_a_patch_needs_an_artifact_that_needs_architectury(self) -> None:
        data = compile_only(self.current)
        row = next(row for row in data["runtimes"] if row["loader"] == "neoforge")
        row["compatibility_patch"] = "neoforge-26.1-break-event-v1"
        with self.assertRaisesRegex(release_matrix.MatrixError, "does not need"):
            release_matrix.validate_matrix(data)

    def test_unknown_architectury_fields_are_refused(self) -> None:
        data = copy.deepcopy(self.current)
        data["runtimes"][0]["architectury"]["scope"] = "build"
        with self.assertRaisesRegex(release_matrix.MatrixError, "unknown fields"):
            release_matrix.validate_matrix(data)

    def test_a_property_without_a_compiling_build_is_refused(self) -> None:
        data = compile_only(self.current)
        properties = self.properties_for(data)
        version = next(
            row["runtime_version"] for row in data["runtimes"] if "architectury" not in row
            and not any(
                other["runtime_version"] == row["runtime_version"] and "architectury" in other
                for other in data["runtimes"]
            )
        )
        properties[f"architectury_api_version_{version.replace('.', '_')}"] = "1.0.0"
        with self.assertRaisesRegex(release_matrix.MatrixError, "no build compiles"):
            release_matrix.validate_build_property_values(data, properties)

    def test_schema_2_still_requires_architectury_everywhere(self) -> None:
        legacy = json.loads(
            (Path(__file__).parent / "fixtures/legacy-schema2-matrix.json").read_text(encoding="utf-8")
        )
        release_matrix.validate_matrix(legacy)
        del legacy["runtimes"][0]["architectury"]
        with self.assertRaisesRegex(release_matrix.MatrixError, "missing"):
            release_matrix.validate_matrix(legacy)


PROJECT = {
    "mod_id": "quickskin",
    "name": "Quick Skin",
    "description": "Skins.",
    "license": "MIT",
    "homepage": "https://example.invalid/home",
    "sources": "https://example.invalid/src",
    "issues": "https://example.invalid/issues",
}


def fabric_artifact(architectury: str | None) -> dict:
    metadata = {"file": "fabric.mod.json", "loader": ">=0.16.0"}
    if architectury is not None:
        metadata["architectury"] = architectury
    return {"loader": "fabric", "metadata_range": "=1.21.1", "metadata": metadata}


def fabric_manifest(architectury: str | None) -> bytes:
    depends = {"fabricloader": ">=0.16.0", "fabric-api": "*", "minecraft": "=1.21.1"}
    if architectury is not None:
        depends["architectury"] = architectury
    return json.dumps({
        "id": "quickskin", "version": "1.0.0", "name": "Quick Skin", "description": "Skins.",
        "license": "MIT",
        "contact": {"homepage": PROJECT["homepage"], "sources": PROJECT["sources"],
                    "issues": PROJECT["issues"]},
        "depends": depends,
        "mixins": ["quickskin.mixins.json", "quickskin-ears.mixins.json"],
        "accessWidener": "quick-skin.accesswidener",
        "entrypoints": {"main": ["a.Main"], "client": ["a.Client"]},
    }).encode()


FABRIC_NAMES = {
    "quickskin.mixins.json", "quickskin-ears.mixins.json", "quick-skin.accesswidener",
    "a/Main.class", "a/Client.class",
}


def neoforge_artifact(architectury: str | None) -> dict:
    metadata = {"file": "META-INF/neoforge.mods.toml", "loader_api": "[4,)", "loader": "[21.1,)"}
    if architectury is not None:
        metadata["architectury"] = architectury
    return {"loader": "neoforge", "metadata_range": "[1.21.1,1.21.2)", "metadata": metadata}


def neoforge_manifest(architectury: str | None) -> bytes:
    dependency = (
        f'\n[[dependencies.quickskin]]\nmodId = "architectury"\ntype = "required"\n'
        f'versionRange = "{architectury}"\nordering = "AFTER"\nside = "BOTH"\n'
        if architectury is not None else ""
    )
    return f'''modLoader = "javafml"
loaderVersion = "[4,)"
license = "MIT"
issueTrackerURL = "{PROJECT["issues"]}"

[[mods]]
modId = "quickskin"
version = "1.0.0"
displayName = "Quick Skin"
displayURL = "{PROJECT["homepage"]}"
description = \'\'\'Skins.\'\'\'

[[mixins]]
config = "quickskin-neoforge.mixins.json"

[[mixins]]
config = "quickskin-ears.mixins.json"

[[dependencies.quickskin]]
modId = "neoforge"
type = "required"
versionRange = "[21.1,)"

[[dependencies.quickskin]]
modId = "minecraft"
type = "required"
versionRange = "[1.21.1,1.21.2)"
{dependency}'''.encode()


NEOFORGE_NAMES = {
    "quickskin-neoforge.mixins.json", "quickskin-ears.mixins.json",
    "com/quickskin/mod/neoforge/QuickSkinForge.class",
}


class ArchitecturyManifestTest(unittest.TestCase):
    def test_fabric_manifest_follows_the_matrix_either_way(self) -> None:
        for declared in (">=13.0.6", None):
            with self.subTest(declared=declared):
                verify_release.verify_fabric_metadata(
                    fabric_manifest(declared), FABRIC_NAMES, fabric_artifact(declared), PROJECT, "1.0.0"
                )
        for manifest, artifact in ((None, ">=13.0.6"), (">=13.0.6", None)):
            with self.subTest(manifest=manifest, artifact=artifact):
                with self.assertRaises(verify_release.VerificationError):
                    verify_release.verify_fabric_metadata(
                        fabric_manifest(manifest), FABRIC_NAMES, fabric_artifact(artifact),
                        PROJECT, "1.0.0",
                    )

    def test_fml_manifest_follows_the_matrix_either_way(self) -> None:
        for declared in ("[13.0.6,)", None):
            with self.subTest(declared=declared):
                verify_release.verify_fml_metadata(
                    neoforge_manifest(declared), NEOFORGE_NAMES, neoforge_artifact(declared),
                    PROJECT, "1.0.0", "",
                )
        for manifest, artifact in ((None, "[13.0.6,)"), ("[13.0.6,)", None)):
            with self.subTest(manifest=manifest, artifact=artifact):
                with self.assertRaises(verify_release.VerificationError):
                    verify_release.verify_fml_metadata(
                        neoforge_manifest(manifest), NEOFORGE_NAMES, neoforge_artifact(artifact),
                        PROJECT, "1.0.0", "",
                    )


if __name__ == "__main__":
    unittest.main()
