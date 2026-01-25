package me.damoebe.threedscreenmc;


import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.apache.commons.io.IOUtils;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector4f;

import java.io.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/*
* This class contains all Mod Events for rendering camera perspectives and crosshair
* */

@Mod.EventBusSubscriber(modid = Main.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ModEvents {

    private static final int smooth_factor = 7; // aka max size of target rotation list

    private static List<Rotation> target_rotations = List.of(new Rotation(1, 1)); // 1 & 1 because of deviation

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

        Player player = Minecraft.getInstance().player;
        if (player == null) return;

        Rotation avgTargetRotation = Rotation.getAverageRotation(target_rotations);

        float cameraYaw = event.getYaw();
        float cameraPitch = event.getPitch();

        float smooth_yaw;
        float smooth_pitch;

        if (Minecraft.getInstance().options.getCameraType().isMirrored()){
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
    }

    // Executes the python face detection file and uses a thread to interpret the output stream and update the target rot
    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event){

        Main.LOGGER.info("Player logged in.");
        Player player = event.getPlayer();
        player.sendSystemMessage(Component.literal("ThreeDScreenMC is activated! " + Main.exception));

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

                        // !!! is sign for rot-data
                        String lineCopy = line.replaceAll("!!!", "");
                        String[] lineArray = lineCopy.split(" ");

                        Rotation target_Rotation = new Rotation((float) Double.parseDouble(lineArray[0]), (float) Double.parseDouble(lineArray[1]));

                        // replace list
                        List<Rotation> newRotations = new ArrayList<>(target_rotations);
                        newRotations.add(target_Rotation);
                        target_rotations = newRotations;

                        // limit list size with smooth factor
                        if (target_rotations.size() >= smooth_factor){
                            target_rotations.removeFirst();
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
}
