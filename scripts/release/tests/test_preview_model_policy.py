from __future__ import annotations

import re
import unittest
from pathlib import Path

from scripts.architecture.source_inventory import java_source


ROOT = Path(__file__).resolve().parents[3]


def strip_java_comments(source: str) -> str:
    source = re.sub(r"/\*.*?\*/", lambda match: "\n" * match.group(0).count("\n"), source, flags=re.DOTALL)
    return re.sub(r"(?<!:)//(?![?]).*", "", source)


class PreviewModelPolicyTest(unittest.TestCase):
    """The preview's own posed models stay plain vanilla parts that no other mod animates.

    Entity Model Features wraps every root baked through the entity model set and drives it with
    the resource pack's animations on each draw, over the pose the preview set, and it replaces
    ``PlayerModel.renderCloak`` with the pack's cape model.
    """

    @classmethod
    def setUpClass(cls) -> None:
        cls.renderer = strip_java_comments(
            java_source("client/rendering/PlayerModelRenderer.java", repository=ROOT).read_text(encoding="utf-8")
        )
        cls.capture = strip_java_comments(
            java_source("client/rendering/CpmModelCapture.java", repository=ROOT).read_text(encoding="utf-8")
        )

    def test_own_models_are_baked_from_vanilla_layer_definitions(self) -> None:
        self.assertNotIn("getEntityModels(", self.renderer)
        self.assertNotIn(".bakeLayer(", self.renderer)
        # The classic and slim models, and the model that draws nothing, which the
        # picture-in-picture pass is handed while a CPM model is drawn in the skin's place
        self.assertEqual(3, self.renderer.count("PlayerModel.createMesh(CubeDeformation.NONE, "))
        self.assertEqual(1, self.renderer.count("hiddenRoot.visible = false;"))
        self.assertIn("ElytraModel.createLayer().bakeRoot()", self.renderer)
        self.assertIn("PlayerCapeModel.createCapeLayer().bakeRoot()", self.renderer)

    def test_the_model_a_cpm_model_is_captured_on_is_baked_the_same_way(self) -> None:
        self.assertNotIn("getEntityModels(", self.capture)
        self.assertNotIn(".bakeLayer(", self.capture)
        self.assertEqual(1, self.capture.count("PlayerModel.createMesh(CubeDeformation.NONE, false)"))
        # Before 1.21.2 a model draws itself as a baby until it is told otherwise
        self.assertIn("MinecraftCompat.INSTANCE.setYoung(captureModel, false);", self.capture)

    def test_own_cloak_is_not_drawn_through_render_cloak(self) -> None:
        self.assertNotIn("renderCloak(", self.renderer)
        self.assertIn('classicRoot.getChild("cloak")', self.renderer)
        self.assertIn('slimRoot.getChild("cloak")', self.renderer)

    def test_skin_menu_keeps_its_front_facing_yaw_in_every_picture_in_picture_path(self) -> None:
        widget = java_source("client/gui/widget/PlayerWidget.java", repository=ROOT).read_text(encoding="utf-8")
        self.assertIn("setShowcaseIdle(context == WidgetContext.SKIN_MENU)", widget)
        manual = self.renderer.split("private static void renderPlayerModelManual(", 1)[1]
        self.assertIn("Axis.YP.rotationDegrees(-yRotation)", manual)
        pip = manual.split("\n    }", 1)[0].rsplit("PreviewEquipment.Worn worn = PreviewEquipment.prepare(", 1)[1]
        self.assertEqual(pip.count("float submittedRotationY ="), 1)
        self.assertIn("boolean showcase = playerData.isShowcaseIdle();", pip)
        self.assertIn("submittedRotationY = showcase ? yRotation : yRotation - 45.0f", pip)
        self.assertIn(".rotateY((float) Math.toRadians(-submittedRotationY))", pip)
        # Two versions of the skin API and the Model.Simple path draw the same turn.
        angles = re.findall(r"graphics\.(?:submitSkinRenderState|skin)\((.*?)\);", pip, re.DOTALL)
        self.assertEqual([call.split(",")[4].strip() for call in angles], ["submittedRotationY"] * 3)
        # Before 26.2 the cape lookup also keys the picture by its rotation.
        self.assertEqual(pip.count("submittedRotationY, -1.0625f, x - boxHalfWidth"), 2)

    def test_title_and_skin_menu_anchor_the_picture_at_the_feet_without_sharing_the_turn(self) -> None:
        widget = java_source("client/gui/widget/PlayerWidget.java", repository=ROOT).read_text(encoding="utf-8")
        context = widget.split("public void setContext(WidgetContext context)", 1)[1].split("\n    }", 1)[0]
        self.assertIn("setShowcaseIdle(context == WidgetContext.SKIN_MENU)", context)
        self.assertIn("setTitlePreview(context == WidgetContext.TITLE_SCREEN)", context)
        manual = self.renderer.split("private static void renderPlayerModelManual(", 1)[1].split("\n    }", 1)[0]
        self.assertIn("poseStack.translate(0.0F, -1.501F, 0.0F)", manual)
        self.assertEqual(manual.count("float submittedScale ="), 1)
        self.assertIn("boolean anchorAtFeet = showcase || playerData.isTitlePreview();", manual)
        self.assertIn("anchorAtFeet ? (PIP_MODEL_ROOT - 1.501f) * submittedScale : 0.0f", manual)
        anchor = manual.index("y -= Math.round(swap.get(SkinSwapAnimation.Whole.LIFT) * scale - drop)")
        self.assertLess(anchor, manual.index("PreviewEquipment.rememberPreview(model, new Matrix4f()"))
        self.assertIn(".scale(submittedScale, submittedScale, -submittedScale)", manual[anchor:])
        self.assertIn(".translate(0.0F, -PIP_MODEL_ROOT, 0.0F)", manual[anchor:])


class ImmersivePoseAnimationPolicyTest(unittest.TestCase):
    """A pack's player animations sit out exactly the draws of a player who plays an immersive pose.

    Entity Model Features animates the model after ``setupAnim``, over the menu's pose; its public
    pause API keeps the pack's model and leaves the pose alone.
    """

    @classmethod
    def setUpClass(cls) -> None:
        cls.poses = strip_java_comments(
            java_source("runtime/EntityModelFeaturesPoses.java", repository=ROOT).read_text(encoding="utf-8")
        )
        cls.bindings = strip_java_comments(
            java_source("runtime/ClientFeatureBindings.java", repository=ROOT).read_text(encoding="utf-8")
        )

    def test_only_the_pause_condition_is_registered(self) -> None:
        self.assertIn('"traben.entity_model_features.EMFAnimationApi"', self.poses)
        self.assertIn('getMethod("registerPauseCondition", Function.class)', self.poses)
        self.assertNotIn("registerVanillaModelCondition", self.poses)
        self.assertNotIn("lockEntityToVanillaModel", self.poses)
        # EMF is optional: no compile-time reference to it
        self.assertNotIn("import traben", self.poses)

    def test_the_condition_is_the_pose_itself(self) -> None:
        self.assertIn("WorldPose.playsAPose(session, entity)", self.poses)
        self.assertIn("EntityModelFeaturesPoses.register();", self.bindings)


if __name__ == "__main__":
    unittest.main()
