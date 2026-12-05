package com.quickskin.mod.e2e;

import com.quickskin.mod.client.hooks.ClientLoader;
import com.quickskin.mod.networking.LoaderNetwork;
import com.quickskin.mod.networking.protocol.ProtocolProfile;
import com.quickskin.mod.networking.protocol.ProtocolSessions;
import com.quickskin.mod.platform.PlatformHelper;
import net.minecraft.client.Minecraft;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;

/** Deterministic activation probe for the exact optional mod installed by the runtime controller. */
public final class CompatibilityProbe {
    private static final Map<String, String> INTEGRATIONS = Map.of(
            "cpm", "com.quickskin.mod.client.compat.CPMCompatIntegration",
            "ears", "com.quickskin.mod.client.compat.EarsCompatIntegration",
            "skin-layers-3d", "com.quickskin.mod.client.rendering.SkinLayers3DIntegration",
            "customnpcs", "com.quickskin.mod.client.compat.CustomNPCsIntegration",
            "essential", "com.quickskin.mod.client.compat.EssentialCompatIntegration",
            "replaymod", "com.quickskin.mod.client.compat.ReplayModHelper",
            "fancymenu", "com.quickskin.mod.client.gui.integration.FancyMenuWidgets"
    );

    public record Result(boolean active, String detail) {}

    /** Not a Quick Skin integration but a mod other mods bring: see {@link #architecturyRouting()}. */
    public static final String ARCHITECTURY = "architectury";

    /**
     * The network each loader must use with Architectury API installed (ADR 0020). Forge 1.20.1
     * shares Architectury's one event channel, which only one mod may own, so Quick Skin must go
     * through Architectury there; every other loader keeps Quick Skin's own network beside it.
     */
    private static final Map<String, Set<String>> NETWORK_WITH_ARCHITECTURY = Map.of(
            "Forge", Set.of("com.quickskin.mod.forge.ArchitecturyForgeNetwork"),
            "Fabric", Set.of(
                    "com.quickskin.mod.fabric.FabricLoaderNetwork",
                    "com.quickskin.mod.fabric.FabricLegacyLoaderNetwork"),
            "NeoForge", Set.of("com.quickskin.mod.neoforge.NeoForgeLoaderNetwork")
    );
    private static final Map<String, String> CLIENT_LOADER = Map.of(
            "Forge", "com.quickskin.mod.forge.ForgeClientLoader",
            "Fabric", "com.quickskin.mod.fabric.FabricClientLoader",
            "NeoForge", "com.quickskin.mod.neoforge.NeoForgeClientLoader"
    );

    private CompatibilityProbe() {}

    public static Result verifyConfiguredIntegration() {
        String modId = System.getProperty("quickskin.e2e.compatibility", "").trim();
        if (ARCHITECTURY.equals(modId)) {
            return architecturyRouting(false);
        }
        String className = INTEGRATIONS.get(modId);
        if (className == null) {
            return new Result(false, "unknown or missing compatibility id: " + modId);
        }
        try {
            Class<?> integration = Class.forName(
                    className, true, CompatibilityProbe.class.getClassLoader());
            Method isAvailable = integration.getMethod("isAvailable");
            Object available = isAvailable.invoke(null);
            if (!Boolean.TRUE.equals(available)) {
                return new Result(false, modId + " integration reported unavailable");
            }
            return new Result(true, modId + " integration active via " + className);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            return new Result(false, modId + " integration probe threw " + cause);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return new Result(false, modId + " integration probe failed: " + e);
        }
    }

    /**
     * Architectury API is loaded, Quick Skin routes its packets through the network its loader
     * must use beside it and its client hooks come from its own loader layer; with
     * {@code requireNegotiated}, the protocol also negotiated over that network, which takes a
     * round trip after the join. Only class names are compared, so the harness never compiles
     * against Architectury.
     */
    public static Result architecturyRouting(boolean requireNegotiated) {
        try {
            String platform = PlatformHelper.getPlatformName();
            if (!PlatformHelper.isModLoaded(ARCHITECTURY)) {
                return new Result(false, "Architectury API is not loaded on " + platform);
            }
            Class.forName("dev.architectury.networking.NetworkManager",
                    false, CompatibilityProbe.class.getClassLoader());
            String network = LoaderNetwork.get().getClass().getName();
            Set<String> expectedNetworks = NETWORK_WITH_ARCHITECTURY.get(platform);
            if (expectedNetworks == null || !expectedNetworks.contains(network)) {
                return new Result(false, "Quick Skin network " + network + " on " + platform
                        + " beside Architectury; expected one of " + expectedNetworks);
            }
            String clientLoader = ClientLoader.get().getClass().getName();
            if (!clientLoader.equals(CLIENT_LOADER.get(platform))) {
                return new Result(false, "Quick Skin client hooks come from " + clientLoader
                        + " on " + platform + "; expected " + CLIENT_LOADER.get(platform));
            }
            String routing = "Architectury API loaded on " + platform
                    + "; Quick Skin network=" + network + "; clientHooks=" + clientLoader;
            if (!requireNegotiated) {
                return new Result(true, routing);
            }
            Minecraft minecraft = Minecraft.getInstance();
            ProtocolProfile profile = minecraft.getConnection() == null ? null
                    : ProtocolSessions.getInstance().clientProfile(minecraft.getConnection());
            if (profile == null || !profile.negotiated()) {
                return new Result(false, "Quick Skin has not negotiated its protocol over "
                        + network + ": " + profile);
            }
            return new Result(true, routing + "; protocol negotiated: " + profile);
        } catch (ClassNotFoundException e) {
            return new Result(false, "Architectury API classes are missing: " + e.getMessage());
        } catch (RuntimeException | LinkageError e) {
            return new Result(false, "Architectury routing probe failed: " + e);
        }
    }
}
