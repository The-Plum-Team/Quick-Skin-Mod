package com.quickskin.mod.runtime;

import com.quickskin.mod.client.immersive.ImmersiveMode;
import com.quickskin.mod.client.rendering.WorldPose;
import com.quickskin.mod.platform.QuickSkinInfo;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.util.function.Function;

/**
 * Keeps Entity Model Features (EMF) from animating a player while that player plays a pose of the
 * immersive skin menu.
 *
 * <p>In the immersive view the player in the world plays the menu's poses: once the game has posed
 * the model, {@code ImmersivePlayerModelMixin} puts the menu's pose on it. A resource pack's player
 * animations (Fresh Animations' Player Extension, Fresh Moves) are played by EMF after that, right
 * before the model is drawn, so they replaced the pose and the menu's pose buttons changed nothing.
 * Other players who see a player's poses had the same.
 *
 * <p>EMF's public {@code EMFAnimationApi} takes conditions under which it pauses a pack's
 * animations for an entity, as it does itself while an emote mod poses the player; the pack's
 * model stays. The condition here holds only while the player plays a pose
 * ({@link WorldPose#playsAPose}), so the pack animates the player again as soon as the menu
 * closes. The API is reached by reflection alone: without EMF, or with a version that lacks it,
 * nothing changes.
 */
@Environment(EnvType.CLIENT)
final class EntityModelFeaturesPoses {
    private static final String API = "traben.entity_model_features.EMFAnimationApi";

    private EntityModelFeaturesPoses() {
    }

    /** Whether {@code entity}, as EMF hands it to a condition, plays a pose now. */
    static boolean playsAPose(Object entity) {
        int session = ImmersiveMode.running() ? ImmersiveMode.session() : WorldPose.NO_SESSION;
        return WorldPose.playsAPose(session, entity);
    }

    /** Registers the condition with EMF, if it is installed. */
    static void register() {
        Class<?> api;
        try {
            api = Class.forName(API);
        } catch (ClassNotFoundException | LinkageError absent) {
            return;
        }
        // EMF hands a condition the entity itself, which implements its EMFEntity interface
        Function<Object, Boolean> condition = EntityModelFeaturesPoses::playsAPose;
        try {
            api.getMethod("registerPauseCondition", Function.class).invoke(null, condition);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException changed) {
            QuickSkinInfo.LOGGER.debug("Entity Model Features has no registerPauseCondition: {}", changed.toString());
        }
    }
}
