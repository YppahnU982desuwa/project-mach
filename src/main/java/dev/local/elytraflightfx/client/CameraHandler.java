package dev.local.elytraflightfx.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;












public class CameraHandler {

    
    private static long lastAimProbeNanos;

    private static double phaseYawA;
    private static double phaseYawB;
    private static double phaseYawC;
    private static double phasePitchA;
    private static double phasePitchB;
    private static double phasePitchC;
    private static double phaseRoll;
    private static double phaseDrift;

    @SubscribeEvent
    public void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        
        
        net.minecraft.client.Minecraft flightMc = net.minecraft.client.Minecraft.getInstance();
        float flightRoll;
        if (RealisticFlight.isRealisticFlying(flightMc.player)) {
            
            
            
            
            float partial = (float) event.getPartialTick();
            
            float[] smoothed = RealisticFlight.smoothedCameraAngles();
            
            
            
            boolean frontView = CameraController.getMode() == CameraController.OFF
                    && flightMc.options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT;
            float[] applied = frontView ? RealisticFlight.frontCameraAngles() : smoothed;
            event.setYaw(applied[0]);
            event.setPitch(applied[1]);
            event.setRoll(RealisticFlight.isRollDisabled() ? 0.0F : applied[2] * RealisticFlight.cameraRollGain());
            
            
            
            
            
            
            if (CameraController.isOrbitActive() && flightMc.player != null) {
                net.minecraft.world.phys.Vec3 orbitPos = event.getCamera().getPosition();
                net.minecraft.world.phys.Vec3 orbitEye = flightMc.player.getEyePosition(partial);
                net.minecraft.world.phys.Vec3 orbitDir = orbitEye.subtract(orbitPos);
                if (orbitDir.lengthSqr() > 0.01D) {
                    orbitDir = orbitDir.normalize();
                    float orbitYaw = (float) Math.toDegrees(Math.atan2(-orbitDir.x, orbitDir.z));
                    float orbitPitch = (float) Math.toDegrees(-Math.asin(Math.max(-1.0D, Math.min(1.0D, orbitDir.y))));
                    event.setYaw(orbitYaw);
                    event.setPitch(orbitPitch);
                    event.setRoll(0.0F);
                }
            }            if (CameraController.isFlybyActive() && flightMc.player != null) {
                net.minecraft.world.phys.Vec3 cameraPos = event.getCamera().getPosition();
                net.minecraft.world.phys.Vec3 eye = flightMc.player.getEyePosition(partial);
                net.minecraft.world.phys.Vec3 dir = eye.subtract(cameraPos);
                if (dir.lengthSqr() > 0.01D) {
                    dir = dir.normalize();
                    float flybyYaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
                    float flybyPitch = (float) Math.toDegrees(-Math.asin(Math.max(-1.0D, Math.min(1.0D, dir.y))));
                    event.setYaw(flybyYaw);
                    event.setPitch(flybyPitch);
                    event.setRoll(0.0F);
                }
            }
            
            
            RealisticFlight.noteViewRoll(event.getRoll());
        } else {
            flightRoll = FlightFeel.getCameraRoll((float) event.getPartialTick());
            if (Math.abs(flightRoll) > 0.01F) {
                event.setRoll(event.getRoll() + flightRoll);
            }
        }
        
        
        
        float ignitionPunch = Math.min(6.0F, ClientFxHandler.getShakePunch());
        float boomPunch = Math.min(6.0F, ClientFxHandler.getCrossingPunch());
        float amplitude;
        if (RealisticFlight.isRealisticFlying(Minecraft.getInstance().player)) {
            amplitude = Math.min(6.0F, ignitionPunch * 0.85F + boomPunch * 2.00F);
        } else {
            amplitude = Math.min(6.0F, ignitionPunch + boomPunch);
        }
        if (CameraController.isFlybyActive() && flightMc.player != null) {
            
            
            
            
            double flybyDistance = event.getCamera().getPosition()
                    .distanceTo(flightMc.player.getEyePosition((float) event.getPartialTick()));
            double flybyDamp = Math.max(0.12D, Math.min(1.0D, 9.0D / Math.max(1.0D, flybyDistance)));
            amplitude *= (float) (0.60D * flybyDamp);
        }
        projectmach$probeAim(event, flightMc);
        
        
        
        float odBuzz = ClientFxHandler.getOverdriveBuzz();
        if (odBuzz > 0.0F) {
            double odTime = System.nanoTime() / 1.0E9D;
            float odYaw = (float) (Math.sin(odTime * 333.0D) * 0.55D
                    + Math.sin(odTime * 445.0D) * 0.30D) * odBuzz;
            float odPitch = (float) (Math.cos(odTime * 297.0D) * 0.45D
                    + Math.cos(odTime * 419.0D) * 0.25D) * odBuzz;
            event.setYaw(event.getYaw() + odYaw);
            event.setPitch(event.getPitch() + odPitch);
        }
        
        
        
        float odRelease = ClientFxHandler.getOdReleaseShake();
        if (odRelease > 0.0F) {
            double releaseTime = System.nanoTime() / 1.0E9D;
            float releaseYaw = (float) (Math.sin(releaseTime * 611.0D) * 0.60D
                    + Math.sin(releaseTime * 887.0D) * 0.40D) * odRelease;
            float releasePitch = (float) (Math.cos(releaseTime * 573.0D) * 0.55D
                    + Math.cos(releaseTime * 941.0D) * 0.45D) * odRelease;
            event.setYaw(event.getYaw() + releaseYaw);
            event.setPitch(event.getPitch() + releasePitch);
        }
        if (amplitude <= 0.02F) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        double speed = 1.35D;

        
        phaseYawA += 12.7D * speed;
        phaseYawB += 21.3D * speed;
        phaseYawC += 33.1D * speed;
        phasePitchA += 15.1D * speed;
        phasePitchB += 24.7D * speed;
        phasePitchC += 35.9D * speed;
        phaseRoll += 18.2D * speed;
        phaseDrift += 0.05D;

        double buzzYaw = Math.sin(phaseYawA) * 0.55D
                + Math.sin(phaseYawB) * 0.30D
                + Math.sin(phaseYawC) * 0.15D;
        double buzzPitch = Math.cos(phasePitchA) * 0.55D
                + Math.cos(phasePitchB) * 0.30D
                + Math.sin(phasePitchC) * 0.15D;
        double buzzRoll = Math.sin(phaseRoll) * 0.45D;
        double drift = Math.sin(phaseDrift) * 0.12D;

        event.setYaw(event.getYaw() + (float) ((buzzYaw + drift) * amplitude));
        event.setPitch(event.getPitch() + (float) ((buzzPitch + drift) * amplitude));
        event.setRoll(event.getRoll() + (float) (buzzRoll * amplitude * 0.5D));
    }

    




    private static void projectmach$probeAim(ViewportEvent.ComputeCameraAngles event, Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.options == null) {
            return;
        }
        if (!mc.options.getCameraType().isFirstPerson() || !ElytraPhysics.wearingUnit(player)
                || RealisticFlight.isRealisticFlying(player)) {
            return;
        }
        long now = System.nanoTime();
        if (now - lastAimProbeNanos < 1_000_000_000L) {
            return;
        }
        lastAimProbeNanos = now;
        float partial = (float) event.getPartialTick();
        float dyaw = Math.abs(net.minecraft.util.Mth.wrapDegrees(event.getYaw() - player.getViewYRot(partial)));
        float dpitch = Math.abs(event.getPitch() - player.getViewXRot(partial));
        double dpos = event.getCamera().getPosition().distanceTo(player.getEyePosition(partial));
        MachProbe.event("aim_cam", String.format(java.util.Locale.ROOT,
                "dyaw=%.3f dpitch=%.3f dpos=%.3f roll=%.2f", dyaw, dpitch, dpos, event.getRoll()));
    }
}
