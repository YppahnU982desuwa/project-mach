package dev.local.elytraflightfx.client;

import net.minecraft.world.entity.Entity;


public final class EntitySharedFlags {

    public static void setFallFlying(Entity entity, boolean flying) {
        try {
            dev.local.elytraflightfx.mixin.EntitySharedFlagInvoker invoker =
                    (dev.local.elytraflightfx.mixin.EntitySharedFlagInvoker) entity;
            invoker.projectmach$setSharedFlag(7, flying);
        } catch (Throwable ignored) {
            
        }
    }

    private EntitySharedFlags() {
    }
}
