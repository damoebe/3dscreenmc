package me.damoebe.threedscreenmc;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import org.slf4j.Logger;

import java.io.*;
import java.nio.charset.StandardCharsets;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(Main.MODID)
public class Main {

    // Define mod id in a common place for everything to reference
    public static final String MODID = "threedscreenmc";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "threedscreenmc" namespace
    public static Minecraft minecraft;

    public Main() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register ourselves for server and other game events we are interested in
        MinecraftForge.EVENT_BUS.register(this);
    }

    public static String exception = "";

    private void commonSetup(final FMLCommonSetupEvent event) {

        // Some common setup code
        File file = new File(System.getProperty("user.home") + "\\AppData\\Local\\Programs\\Python\\Python312\\python.exe");
        if (file.exists()){
            LOGGER.info("Python.exe found!");
            // install everything needed for python face-detection
            try {
                Runtime runtime = Runtime.getRuntime();
                runtime.exec("pip install mediapipe");
                runtime.exec("pip install screeninfo");
                runtime.exec("pip install opencv-python");
            } catch (IOException e) {
                exception = e.getMessage();
                throw new RuntimeException(e);
            }
        }else{
            LOGGER.error("Can not find the python exe! Please make sure to have your python.exe located in "
                    + System.getProperty("user.home") + "\\AppData\\Local\\Programs\\Python\\Python312\\python.exe");
        }
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts

    }

    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @Mod.EventBusSubscriber(modid = MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            // Some client setup code
            minecraft = Minecraft.getInstance();
        }
    }
}
