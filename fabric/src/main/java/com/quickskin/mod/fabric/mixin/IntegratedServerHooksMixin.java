package com.quickskin.mod.fabric.mixin;

import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import com.quickskin.mod.event.ServerHooks;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fabric: the server of a hosted world finished its own initialisation. */
@Mixin(IntegratedServer.class)
public abstract class IntegratedServerHooksMixin {
    @Inject(method = "initServer", at = @At("RETURN"))
    private void quickskin$serverStarting(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            ServerHooks.fire(ServerHooks.SERVER_STARTING, (MinecraftServer) (Object) this);
        }
    }
}
