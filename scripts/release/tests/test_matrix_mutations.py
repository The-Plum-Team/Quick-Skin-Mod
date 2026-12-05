from __future__ import annotations

import copy
import io
import json
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch


ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "scripts" / "release"))
sys.path.insert(0, str(ROOT / "e2e"))

import matrix as release_matrix  # noqa: E402
import scenario_contract  # noqa: E402


class ReleaseMatrixMutationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.base = json.loads(
            (Path(__file__).parent / "fixtures/legacy-schema2-matrix.json").read_text(encoding="utf-8")
        )

    def test_authoritative_checkout_validates_all_active_modules_and_targets(self) -> None:
        release_matrix.load_matrix(ROOT / "release/release-matrix.json")

    def mutated(self) -> dict:
        return copy.deepcopy(self.base)

    def artifact(self, data: dict, loader: str) -> dict:
        return next(row for row in data["artifacts"] if row["loader"] == loader)

    def fml_artifact(self, data: dict) -> dict:
        return next(row for row in data["artifacts"] if row["loader"] != "fabric")

    def assert_invalid(self, data: dict, message: str) -> None:
        with self.assertRaisesRegex(release_matrix.MatrixError, message):
            release_matrix.validate_matrix(data)

    def make_source_fixture(self, root: Path) -> Path:
        matrix_path = root / "release" / "release-matrix.json"
        matrix_path.parent.mkdir(parents=True)
        for module, routes in self.base["source_overlays"].items():
            source_root = root / module / "src"
            (source_root / "main" / "java").mkdir(parents=True)
            for overlay in routes.values():
                marker = source_root / overlay / "resources" / "fixture.marker"
                marker.parent.mkdir(parents=True)
                marker.write_text("live\n", encoding="utf-8")
        return matrix_path

    def add_module_fixture(self, root: Path) -> None:
        graph = ROOT / "architecture" / "modules.json"
        destination = root / "architecture" / "modules.json"
        destination.parent.mkdir(parents=True)
        destination.write_bytes(graph.read_bytes())
        for module in json.loads(graph.read_bytes())["modules"]:
            (root / module["path"]).mkdir(parents=True, exist_ok=True)

    def write_java_fixture(self, root: Path, module: str, source_set: str = "main") -> Path:
        path = root / module / "src" / source_set / "java/com/quickskin/mod/Fixture.java"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text("package com.quickskin.mod; final class Fixture {}\n", encoding="utf-8")
        return path

    def test_checked_in_matrix_is_valid(self) -> None:
        release_matrix.validate_matrix(self.mutated())

    def test_legacy_e2e_policy_is_rejected_and_narrowly_normalized(self) -> None:
        legacy = self.mutated()
        legacy["scheduled_scenarios"] = ["fabricated"]
        legacy["pr_scenarios"] = ["also-fabricated"]
        for runtime in legacy["runtimes"]:
            runtime["scenario"] = "stale-default"
        untouched = copy.deepcopy(legacy)

        normalized = release_matrix.normalize_legacy_e2e_policy(legacy)

        self.assertEqual(untouched, legacy)
        expected = copy.deepcopy(legacy)
        del expected["scheduled_scenarios"]
        del expected["pr_scenarios"]
        for runtime in expected["runtimes"]:
            del runtime["scenario"]
        self.assertEqual(expected, normalized)
        release_matrix.validate_matrix(normalized)
        self.assert_invalid(legacy, "legacy E2E policy fields")

        runtime_only = self.mutated()
        runtime_only["runtimes"][0]["scenario"] = "stale-default"
        self.assert_invalid(runtime_only, "runtime rows must not own E2E scenario policy")

    def test_player_armor_stands_retirement_preserves_other_suggestions(self) -> None:
        legacy = self.mutated()
        first, second = legacy["artifacts"][:2]
        first["metadata"]["suggests"] = {"pas": "*", "another-mod": ">=1"}
        second["metadata"]["suggests"] = {"pas": "*"}
        untouched = copy.deepcopy(legacy)

        normalized = release_matrix.retire_player_armor_stands_metadata(legacy)

        self.assertEqual(untouched, legacy)
        self.assertEqual(
            {"another-mod": ">=1"},
            normalized["artifacts"][0]["metadata"]["suggests"],
        )
        self.assertNotIn("suggests", normalized["artifacts"][1]["metadata"])
        release_matrix.validate_matrix(normalized)

        malformed = self.mutated()
        malformed["artifacts"][0]["metadata"]["suggests"] = "pas"
        with self.assertRaisesRegex(
            release_matrix.MatrixError,
            "metadata.suggests must be an object",
        ):
            release_matrix.retire_player_armor_stands_metadata(malformed)

    def test_scenario_addition_and_order_come_only_from_contract(self) -> None:
        contract_payload = json.loads(
            (ROOT / "e2e" / "scenario-contract.json").read_text(
                encoding="utf-8"
            )
        )
        extra = copy.deepcopy(contract_payload["scenarios"][0])
        extra["scenario"] = "contract-only-extra"
        extra["execution_profiles"] = ["pr", "release"]
        contract_payload["scenarios"].append(extra)
        for capture_id, regions in list(contract_payload["review_regions"].items()):
            if capture_id.startswith("phase0-smoke."):
                contract_payload["review_regions"][
                    capture_id.replace("phase0-smoke.", "contract-only-extra.", 1)
                ] = copy.deepcopy(regions)

        with tempfile.TemporaryDirectory() as temporary:
            contract_path = Path(temporary) / "scenario-contract.json"
            contract_path.write_text(
                json.dumps(contract_payload) + "\n",
                encoding="utf-8",
            )
            added_contract = scenario_contract.load_contract(contract_path)
            release_matrix.validate_matrix(
                self.mutated(),
                contract=added_contract,
            )
            emitted = release_matrix.gha_matrix(
                self.mutated(),
                "pr-anchors",
                "3.0.0",
                contract=added_contract,
            )
            self.assertTrue(emitted["include"])
            self.assertEqual(
                ",".join(added_contract.scenarios_for_profile("pr")),
                emitted["include"][0]["scenarios"],
            )

            contract_payload["scenarios"].reverse()
            contract_path.write_text(
                json.dumps(contract_payload) + "\n",
                encoding="utf-8",
            )
            reordered_contract = scenario_contract.load_contract(
                contract_path
            )
            reordered = release_matrix.gha_matrix(
                self.mutated(),
                "runtime",
                "3.0.0",
                contract=reordered_contract,
            )
            self.assertEqual(
                ",".join(
                    reordered_contract.scenarios_for_profile("release")
                ),
                reordered["include"][0]["scenarios"],
            )

        matrix_source = Path(release_matrix.__file__).read_text(
            encoding="utf-8"
        )
        self.assertNotIn('startswith("propagation")', matrix_source)
        self.assertNotIn("scheduled_scenarios", self.base)
        self.assertNotIn("pr_scenarios", self.base)
        self.assertTrue(
            all("scenario" not in runtime for runtime in self.base["runtimes"])
        )

    def test_normalize_cli_atomically_writes_validated_matrix(self) -> None:
        legacy = self.mutated()
        legacy["scheduled_scenarios"] = ["ignored"]
        legacy["pr_scenarios"] = ["ignored"]
        for runtime in legacy["runtimes"]:
            runtime["scenario"] = "ignored"
        legacy["artifacts"][0]["metadata"]["suggests"] = {
            "pas": "*",
            "kept": "*",
        }
        with tempfile.TemporaryDirectory() as temporary:
            matrix_path = Path(temporary) / "release-matrix.json"
            matrix_path.write_text(
                json.dumps(legacy),
                encoding="utf-8",
            )
            argv = [
                "matrix.py",
                "--matrix",
                str(matrix_path),
                "--normalize-e2e-policy",
                "--retire-player-armor-stands",
                "--write",
            ]
            with (
                patch.object(sys, "argv", argv),
                patch.object(
                    release_matrix,
                    "validate_matrix_file",
                    side_effect=lambda _path, data: (
                        release_matrix.validate_matrix(data)
                    ),
                ),
                patch("builtins.print") as print_mock,
            ):
                self.assertEqual(0, release_matrix.main())
                print_mock.assert_not_called()

            written = json.loads(matrix_path.read_text(encoding="utf-8"))
            expected = release_matrix.normalize_legacy_e2e_policy(legacy)
            expected = release_matrix.retire_player_armor_stands_metadata(expected)
            self.assertEqual(
                expected,
                written,
            )
            release_matrix.validate_matrix(written)

    def test_no_runtime_row_may_name_a_compatibility_patch(self) -> None:
        data = self.mutated()
        data["runtimes"][0]["compatibility_patch"] = "neoforge-26.1-break-event-v1"
        self.assert_invalid(data, "names a compatibility patch; none exists")

    def shared_source_matrix(self) -> dict:
        return release_matrix.read_matrix_data(ROOT / "release/release-matrix.json")

    def test_shared_source_artifacts_need_no_architectury(self) -> None:
        data = self.shared_source_matrix()
        release_matrix.validate_matrix(data)
        self.assertFalse(release_matrix.architectury_required(data))
        self.assertEqual(
            ["forge"],
            sorted({row["loader"] for row in data["runtimes"] if "architectury" in row}),
        )
        for row in release_matrix.gha_matrix(data, "publications", "1.2.3")["include"]:
            with self.subTest(publication=row["artifact_node"]):
                self.assertNotIn("architectury", json.dumps(row))

        declared = self.shared_source_matrix()
        self.artifact(declared, "fabric")["metadata"]["architectury"] = ">=1"
        self.assert_invalid(declared, "declares Architectury, which no Quick Skin artifact needs")

        for loader in ("fabric", "neoforge"):
            compiled = self.shared_source_matrix()
            next(row for row in compiled["runtimes"] if row["loader"] == loader)[
                "architectury"
            ] = {"kind": "maven", "version": "1.0.0"}
            with self.subTest(loader=loader):
                self.assert_invalid(compiled, "only the Forge build compiles against")

        for field, value in (("scope", "build"), ("required", False)):
            unknown = self.shared_source_matrix()
            next(row for row in unknown["runtimes"] if row["loader"] == "forge")[
                "architectury"
            ][field] = value
            with self.subTest(field=field):
                self.assert_invalid(unknown, "Architectury has unknown fields")

        unlocked = self.shared_source_matrix()
        next(row for row in unlocked["runtimes"] if row["loader"] == "forge")[
            "architectury"
        ] = {"kind": "maven", "version": ""}
        self.assert_invalid(unlocked, "must use a locked Maven Architectury version")

    def test_architectury_properties_follow_the_rows_that_compile_against_it(self) -> None:
        data = self.shared_source_matrix()
        properties = release_matrix.read_properties(ROOT / "gradle.properties")
        release_matrix.validate_build_property_values(data, properties)

        stale = dict(properties, architectury_api_version_1_21_1="13.0.6")
        with self.assertRaisesRegex(release_matrix.MatrixError, "no build compiles against it"):
            release_matrix.validate_build_property_values(data, stale)

        missing = dict(properties)
        del missing["architectury_api_version_1_20_1"]
        with self.assertRaisesRegex(release_matrix.MatrixError, "architectury_api_version_1_20_1"):
            release_matrix.validate_build_property_values(data, missing)

    def test_historical_matrix_still_requires_architectury_beside_every_artifact(self) -> None:
        data = self.mutated()
        self.assertTrue(release_matrix.architectury_required(data))
        for row in release_matrix.gha_matrix(data, "publications", "1.2.3")["include"]:
            with self.subTest(publication=row["artifact_node"]):
                self.assertIn("architectury-api(required)", json.dumps(row))

        unlocked = self.mutated()
        del unlocked["runtimes"][0]["architectury"]
        self.assert_invalid(unlocked, "runtime row missing \\['architectury'\\]")

        undeclared = self.mutated()
        del self.artifact(undeclared, "fabric")["metadata"]["architectury"]
        self.assert_invalid(undeclared, "metadata disagrees with its tested Architectury")

    def test_version_can_explicitly_select_no_remap(self) -> None:
        data = self.mutated()
        version = data["unit_test_version"]
        for artifact in data["artifacts"]:
            if artifact["artifact_version"] != version:
                continue
            artifact["no_remap"] = True
            prefix = f":{artifact['loader']}:{version}:"
            artifact["gradle_task"] = prefix + "shadowJar"
            artifact["harness_task"] = prefix + "e2eHarnessJar"
        release_matrix.validate_matrix(data)

    def test_new_java_major_is_data_not_an_allowlist_change(self) -> None:
        data = self.mutated()
        version = data["unit_test_version"]
        for artifact in data["artifacts"]:
            if artifact["artifact_version"] == version:
                artifact["java"] = 26
        for runtime in data["runtimes"]:
            if runtime["runtime_version"] == version:
                runtime["java"] = 26
        release_matrix.validate_matrix(data)

    def test_paired_lanes_must_agree_on_no_remap(self) -> None:
        data = self.mutated()
        artifact = self.artifact(data, "fabric")
        prefix = f":fabric:{artifact['artifact_version']}:"
        artifact["no_remap"] = True
        artifact["gradle_task"] = prefix + "shadowJar"
        artifact["harness_task"] = prefix + "e2eHarnessJar"
        self.assert_invalid(data, "disagree on Java/no_remap")

    def test_task_names_follow_explicit_no_remap(self) -> None:
        data = self.mutated()
        artifact = data["artifacts"][0]
        artifact["gradle_task"] = (
            f":{artifact['loader']}:{artifact['artifact_version']}:shadowJar"
        )
        self.assert_invalid(data, "Gradle task must be")

    def test_overlay_routes_cannot_name_unknown_versions(self) -> None:
        data = self.mutated()
        data["source_overlays"]["common"]["99.9"] = "legacy99_9"
        self.assert_invalid(data, "names unsupported versions.*99.9")

    def test_overlay_routes_require_legacy_roots(self) -> None:
        data = self.mutated()
        version = next(iter(data["source_overlays"]["common"]))
        data["source_overlays"]["common"][version] = "v1_20_1"
        self.assert_invalid(data, "must name legacy")

        traversal = self.mutated()
        traversal["source_overlays"]["common"][version] = "legacy../../escape"
        self.assert_invalid(traversal, "must name legacy")

    def test_source_root_validation_rejects_orphans_and_retired_snapshots(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            matrix_path = self.make_source_fixture(root)
            orphan = root / "fabric" / "src" / "legacy_orphan" / "java" / "Orphan.java"
            orphan.parent.mkdir(parents=True)
            orphan.write_text("final class Orphan {}\n", encoding="utf-8")
            with self.assertRaisesRegex(release_matrix.MatrixError, "overlay roots disagree"):
                release_matrix.validate_source_roots(matrix_path, self.base)

        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            matrix_path = self.make_source_fixture(root)
            loader = self.fml_artifact(self.base)["loader"]
            oracle = root / loader / "src" / "v99" / "java" / "Oracle.java"
            oracle.parent.mkdir(parents=True)
            oracle.write_text("final class Oracle {}\n", encoding="utf-8")
            with self.assertRaisesRegex(release_matrix.MatrixError, "version snapshots remain"):
                release_matrix.validate_source_roots(matrix_path, self.base)

    def test_source_root_validation_caps_live_class_copies(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            data = self.mutated()
            data["source_overlays"]["common"]["fixture"] = "legacy_fixture"
            matrix_path = root / "release" / "release-matrix.json"
            matrix_path.parent.mkdir(parents=True)
            for module, routes in data["source_overlays"].items():
                source_root = root / module / "src"
                (source_root / "main" / "java").mkdir(parents=True)
                for overlay in routes.values():
                    marker = source_root / overlay / "resources" / "fixture.marker"
                    marker.parent.mkdir(parents=True)
                    marker.write_text("live\n", encoding="utf-8")
            relative = Path("com/quickskin/mod/Duplicated.java")
            active_overlay = next(iter(self.base["source_overlays"]["common"].values()))
            roots = [
                root / "common" / "src" / "main" / "java",
                root / "common" / "src" / active_overlay / "java",
                root / "common" / "src" / "legacy_fixture" / "java",
            ]
            for java_root in roots:
                source = java_root / relative
                source.parent.mkdir(parents=True, exist_ok=True)
                source.write_text("final class Duplicated {}\n", encoding="utf-8")
            with self.assertRaisesRegex(release_matrix.MatrixError, "two-copy overlay limit"):
                release_matrix.validate_source_roots(matrix_path, data)

    def test_module_source_roots_use_common_routes_but_allow_absent_overlays(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            matrix_path = self.make_source_fixture(root)
            self.add_module_fixture(root)
            overlay = next(iter(self.base["source_overlays"]["common"].values()))
            self.write_java_fixture(root, "modules/preview-rendering", overlay)
            release_matrix.validate_source_roots(matrix_path, self.base)

    def test_module_source_roots_reject_orphans_snapshots_and_versioned_pure_java(self) -> None:
        overlay = next(iter(self.base["source_overlays"]["common"].values()))
        for module, source_set, message in (
            ("modules/preview-rendering", "legacy_orphan", "overlay roots disagree"),
            ("modules/preview-rendering", "v99", "version snapshots remain"),
            ("modules/content-core", overlay, "overlay roots disagree"),
        ):
            with self.subTest(module=module, source_set=source_set), tempfile.TemporaryDirectory() as temporary:
                root = Path(temporary)
                matrix_path = self.make_source_fixture(root)
                self.add_module_fixture(root)
                self.write_java_fixture(root, module, source_set)
                with self.assertRaisesRegex(release_matrix.MatrixError, message):
                    release_matrix.validate_source_roots(matrix_path, self.base)

    def test_assembly_rejects_duplicate_module_owners_including_overlay_only_sources(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            matrix_path = self.make_source_fixture(root)
            self.add_module_fixture(root)
            overlay = next(iter(self.base["source_overlays"]["common"].values()))
            self.write_java_fixture(root, "modules/preview-rendering", overlay)
            self.write_java_fixture(root, "common")
            with self.assertRaisesRegex(release_matrix.MatrixError, "multiple owners.*assembled JAR"):
                release_matrix.validate_source_roots(matrix_path, self.base)

    def test_loader_sources_are_mutually_exclusive_but_cannot_duplicate_shared_sources(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            matrix_path = self.make_source_fixture(root)
            self.add_module_fixture(root)
            for loader in {artifact["loader"] for artifact in self.base["artifacts"]}:
                self.write_java_fixture(root, loader)
            release_matrix.validate_source_roots(matrix_path, self.base)
            self.write_java_fixture(root, "modules/minecraft-adapter")
            with self.assertRaisesRegex(release_matrix.MatrixError, "multiple owners.*assembled JAR"):
                release_matrix.validate_source_roots(matrix_path, self.base)

    def test_unified_matrix_requires_graph_and_allows_multiple_families_in_one_owner(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            matrix_path = self.make_source_fixture(root)
            data = self.mutated()
            data["schema_version"] = 3
            with self.assertRaisesRegex(release_matrix.MatrixError, "invalid source module graph"):
                release_matrix.validate_source_roots(matrix_path, data)
            self.add_module_fixture(root)
            data["source_overlays"]["common"]["fixture"] = "legacy_fixture"
            marker = root / "common/src/legacy_fixture/resources/fixture.marker"
            marker.parent.mkdir(parents=True)
            marker.write_text("live\n", encoding="utf-8")
            for source_set in {"main", *data["source_overlays"]["common"].values()}:
                self.write_java_fixture(root, "modules/preview-rendering", source_set)
            release_matrix.validate_source_roots(matrix_path, data)

    def test_module_sources_cannot_escape_through_directory_or_file_links(self) -> None:
        for linked_directory in (True, False):
            with self.subTest(directory=linked_directory), tempfile.TemporaryDirectory() as temporary:
                root = Path(temporary)
                matrix_path = self.make_source_fixture(root)
                self.add_module_fixture(root)
                source = self.write_java_fixture(root, "modules/preview-rendering")
                if linked_directory:
                    target = source.parent / "alias"
                    target.symlink_to(root / "common", target_is_directory=True)
                else:
                    source.unlink()
                    source.symlink_to(root / "architecture/modules.json")
                with self.assertRaisesRegex(release_matrix.MatrixError, "symbolic links"):
                    release_matrix.validate_source_roots(matrix_path, self.base)

    def test_no_remap_is_required_and_boolean(self) -> None:
        missing = self.mutated()
        del missing["artifacts"][0]["no_remap"]
        self.assert_invalid(missing, "missing.*no_remap")

        wrong_type = self.mutated()
        wrong_type["artifacts"][0]["no_remap"] = "false"
        self.assert_invalid(wrong_type, "no_remap must be a boolean")

    def test_metadata_range_is_explicit_and_loader_shaped(self) -> None:
        missing = self.mutated()
        del missing["artifacts"][0]["metadata_range"]
        self.assert_invalid(missing, "missing.*metadata_range")

        fabric_broad = self.mutated()
        fabric = self.artifact(fabric_broad, "fabric")
        version = fabric["artifact_version"]
        fabric["metadata_range"] = f">={version}"
        self.assert_invalid(fabric_broad, f"metadata_range must be ={version}")

        fml_wrong_lower = self.mutated()
        row = self.fml_artifact(fml_wrong_lower)
        row["metadata_range"] = "[0.0,0.1)"
        self.assert_invalid(fml_wrong_lower, "must start at its exact version")

        fml_broad = self.mutated()
        row = self.fml_artifact(fml_broad)
        row["metadata_range"] = f"[{row['artifact_version']},999)"
        self.assert_invalid(fml_broad, "immediate patch successor")

        duplicated = self.mutated()
        duplicated["artifacts"][0]["metadata"]["minecraft"] = (
            duplicated["artifacts"][0]["metadata_range"]
        )
        self.assert_invalid(duplicated, "only in metadata_range")

    def test_fml_pack_formats_are_explicit_positive_integers(self) -> None:
        missing = self.mutated()
        fml = self.fml_artifact(missing)
        del fml["metadata"]["pack_format"]
        self.assert_invalid(missing, "metadata.pack_format must be a positive integer")

        wrong_type = self.mutated()
        fml = self.fml_artifact(wrong_type)
        fml["metadata"]["server_data_pack_format"] = "15"
        self.assert_invalid(
            wrong_type,
            "metadata.server_data_pack_format must be a positive integer",
        )

        fabric = self.mutated()
        self.artifact(fabric, "fabric")["metadata"]["pack_format"] = 15
        self.assert_invalid(fabric, "must not declare FML pack formats")

    def test_inert_matrix_snapshot_uses_its_explicit_build_properties(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            matrix_path = root / "source-release-matrix.json"
            properties_path = root / "source-gradle.properties"
            matrix_path.write_text(json.dumps(self.base), encoding="utf-8")
            properties_path.write_bytes((Path(__file__).parent / "fixtures/legacy-schema2.properties").read_bytes())

            loaded = release_matrix.load_matrix_snapshot(
                matrix_path, properties_path
            )

            self.assertEqual(self.base, loaded)
            self.assertEqual(
                "3.0.0",
                release_matrix.read_mod_version_from_properties(
                    properties_path, loaded
                ),
            )

            properties_path.write_text(
                properties_path.read_text(encoding="utf-8")
                + "\nminecraft_version_99_9=99.9\n",
                encoding="utf-8",
            )
            with self.assertRaisesRegex(
                release_matrix.MatrixError,
                "belongs to no supported Minecraft version",
            ):
                release_matrix.load_matrix_snapshot(matrix_path, properties_path)

    def test_snapshot_cli_emits_actions_matrix_without_source_checkout(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            matrix_path = root / "source-release-matrix.json"
            properties_path = root / "source-gradle.properties"
            matrix_path.write_text(json.dumps(self.base), encoding="utf-8")
            properties_path.write_bytes((Path(__file__).parent / "fixtures/legacy-schema2.properties").read_bytes())
            output = io.StringIO()

            with (
                patch.object(
                    sys,
                    "argv",
                    [
                        "matrix.py",
                        "--matrix",
                        str(matrix_path),
                        "--matrix-properties",
                        str(properties_path),
                        "--kind",
                        "pr-anchors",
                    ],
                ),
                redirect_stdout(output),
            ):
                result = release_matrix.main()

            mod_version = release_matrix.read_mod_version_from_properties(
                properties_path, self.base
            )
            self.assertEqual(0, result)
            self.assertEqual(
                release_matrix.gha_matrix(
                    self.base, "pr-anchors", mod_version
                ),
                json.loads(output.getvalue()),
            )

    def test_orphan_versioned_gradle_property_is_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            release_dir = root / "release"
            release_dir.mkdir()
            matrix_path = release_dir / "release-matrix.json"
            matrix_path.write_text(json.dumps(self.base), encoding="utf-8")
            properties = (ROOT / "gradle.properties").read_text(encoding="utf-8")
            (root / "gradle.properties").write_text(
                properties + "\nminecraft_version_99_9=99.9\n",
                encoding="utf-8",
            )
            with self.assertRaisesRegex(
                release_matrix.MatrixError, "belongs to no supported Minecraft version"
            ):
                release_matrix.validate_build_properties(matrix_path, self.base)


if __name__ == "__main__":
    unittest.main()
