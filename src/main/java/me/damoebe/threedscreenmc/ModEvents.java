package me.damoebe.threedscreenmc;


import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.apache.commons.io.IOUtils;

import java.io.*;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/*
* This class contains all Mod Events for rendering camera perspectives and crosshair
* */

@Mod.EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ModEvents {

    private static final int smooth_factor = 7; // aka max size of target rotation list

    private static List<Rotation> target_rotations = List.of(new Rotation(1, 1)); // 1 & 1 because of deviation
    private static List<Double> target_shifts = List.of(0.0);

    // remove default vanilla crosshair

    @SubscribeEvent
    public static void onGuiRender(RenderGuiOverlayEvent.Pre event){
        if (event.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type()) {
            event.setCanceled(true);
        }
    }


    // Changes the camera pitch and yaw relative to the average target rotation
    @SubscribeEvent
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        Player player = Main.minecraft.player;
        if (player == null) return;

        Rotation avgTargetRotation = Rotation.getAverageRotation(target_rotations);
        double avgTargetShift = getAverageTargetShift();
        float cameraYaw = event.getYaw();
        float cameraPitch = event.getPitch();

        float smooth_yaw;
        float smooth_pitch;

        if (Main.minecraft.options.getCameraType().isMirrored()){
            // invert pitch and turn yaw by 180 deg for 3. perspective
            smooth_yaw = (cameraYaw-180) + ((player.getYRot() + avgTargetRotation.getYaw()) - event.getYaw());
            smooth_pitch = cameraPitch + ((player.getXRot() + avgTargetRotation.getPitch()) + event.getPitch());
        }else{
            // default yaw and pitch calculation
            smooth_yaw = cameraYaw + ((player.getYRot() + avgTargetRotation.getYaw()) - event.getYaw());
            smooth_pitch = cameraPitch + ((player.getXRot() + avgTargetRotation.getPitch()) - event.getPitch());
        }

        // change the camera cameraYaw and cameraPitch -> player rotation is not influenced
        event.setYaw(smooth_yaw);
        event.setPitch(smooth_pitch);
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 cameraPosition = camera.getPosition();
        Vec3 playerLookAngle = player.getLookAngle();
        Vec3 shiftVec = new Vec3(playerLookAngle.x*avgTargetShift, playerLookAngle.y*avgTargetShift,
                playerLookAngle.z*avgTargetShift);
        Vec3 newCameraPosition = cameraPosition.add(shiftVec);
        try {
            SET_POSITION_METHOD.invoke(camera, newCameraPosition.x, newCameraPosition.y, newCameraPosition.z);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static Double getAverageTargetShift(){
        Double averageTargetShift = 0.0;
        for (Double targetShift : target_shifts){
            averageTargetShift += targetShift;
        }
        return averageTargetShift/target_shifts.size();
    }

    private static final Method SET_POSITION_METHOD = ObfuscationReflectionHelper.findMethod(
            Camera.class,
            "m_90581_",
            double.class, double.class, double.class
    );

    // Executes the python face detection file and uses a thread to interpret the output stream and update the target rot
    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event){

        Main.LOGGER.info("Player logged in.");
        Player player = event.getPlayer();
        //player.sendSystemMessage(Component.empty().append("ThreeDScreenMC is activated! " + Main.exception));

        Thread thread = new Thread(() -> {

            // python analyser file
            InputStream is = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream("face_detector.py");
            Reader reader = new InputStreamReader(is);

            File faceFile = new File(System.getProperty("user.home") + "/face_detector.py");
            try {
                faceFile.createNewFile();
                OutputStream outputStream = new FileOutputStream(faceFile);
                IOUtils.copy(reader, outputStream);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }

            // TODO: replace with default python exe 
            ProcessBuilder builder = new ProcessBuilder(System.getProperty("user.home") + "\\AppData\\Local\\Programs\\Python\\Python312\\python.exe", faceFile.getAbsolutePath());


            builder.redirectErrorStream(true);

            try {
                Process process = builder.start();

                BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()));
                while (true){
                    String line = br.readLine();
                    if ((line != null) && (line.contains("!!!"))) {

                        // !!! is sign for data
                        String lineCopy = line.replaceAll("!!!", "");
                        String[] lineArray = lineCopy.split(" ");
                        float z = estimate_Z((float) Double.parseDouble(lineArray[2]));

                        double shift = calcShift(Double.parseDouble(lineArray[0]), Double.parseDouble(lineArray[1]), z);
                        //player.sendSystemMessage(Component.literal(String.valueOf("x " + lineArray[0] + " y " + lineArray[1] + " z " + z)));
                        player.sendSystemMessage(Component.literal(String.valueOf("uncalibrated z " + lineArray[2])));
                        List<Double> newShifts = new ArrayList<>(target_shifts);
                        newShifts.add(shift);
                        target_shifts = newShifts;

                        Rotation target_Rotation = calcRotation(Double.parseDouble(lineArray[0]), Double.parseDouble(lineArray[1]), z, shift);

                        // replace list
                        List<Rotation> newRotations = new ArrayList<>(target_rotations);
                        newRotations.add(target_Rotation);
                        target_rotations = newRotations;

                        // limit list size with smooth factor
                        if (target_rotations.size() >= smooth_factor){
                            target_rotations.remove(0);
                            target_shifts.remove(0);
                        }

                    }else{
                        Main.LOGGER.warn(line);
                        Main.LOGGER.warn("Can not read the stream. If face detection does not work check log for errors.");
                    }

                }
            } catch (IOException e) {
                Main.LOGGER.warn("Something went wrong...");
                throw new RuntimeException(e);
            }
        });
        thread.start();
    }
    // TODO: FIX THIS
    private static float estimate_Z(float faceSize){
        double factor1 = 1/58800000000l, factor2 = 73/5880000l, factor3 = 269/98;
        return (float) (factor1*(faceSize*faceSize)+factor2*faceSize+factor3); // REWORK camera quadratic growth (with guided setup)
    }
    private static double calcShift(double x, double y, double z){

        double max_x = 0.5;
        double max_y = 0.5; //0.2812 TODO: fix y
        double shift_from_x = (Math.sqrt(4*max_x*Math.abs(x)+(z*z))-z)/2;
        double shift_from_y = (Math.sqrt(4*max_y*Math.abs(y)+(z*z))-z)/2;

        return Math.max(shift_from_x, shift_from_y);
    }
    private static Rotation calcRotation(double x, double y, double z, double shift){
        float yaw = (float) Math.toDegrees(Math.atan(x/(shift+z)));
        float pitch = (float) Math.toDegrees(Math.atan(y/(shift+z)));
        return new Rotation(yaw, pitch);
    }
}
