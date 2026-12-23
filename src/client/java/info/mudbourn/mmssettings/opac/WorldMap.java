package info.mudbourn.mmssettings.opac;

import java.lang.reflect.Field;

import info.mudbourn.mmssettings.MmsSettings;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;

final class WorldMap {
    private WorldMap() {
    }

    static boolean available() {
        return FabricLoader.getInstance().isModLoaded("xaeroworldmap");
    }

    static void open(Screen parent, ChunkPos chunk) {
        Minecraft minecraft = Minecraft.getInstance();

        try {
            Class<?> sessionType = Class.forName("xaero.map.WorldMapSession");
            Object session = sessionType.getMethod("getCurrentSession").invoke(null);
            Class<?> processorType = Class.forName("xaero.map.MapProcessor");
            Object processor = sessionType.getMethod("getMapProcessor").invoke(session);
            Class<?> mapType = Class.forName("xaero.map.gui.GuiMap");
            Object map = mapType.getConstructor(
                Screen.class,
                Screen.class,
                processorType,
                Entity.class
            ).newInstance(
                parent,
                parent,
                processor,
                minecraft.getCameraEntity()
            );

            field(
                mapType,
                "cameraX"
            ).setDouble(
                map,
                chunk.getMiddleBlockX() + 0.5
            );
            field(
                mapType,
                "cameraZ"
            ).setDouble(
                map,
                chunk.getMiddleBlockZ() + 0.5
            );
            field(
                mapType,
                "shouldResetCameraPos"
            ).setBoolean(
                map,
                false
            );
            minecraft.gui.setScreen((Screen) map);
        } catch (ReflectiveOperationException | RuntimeException error) {
            MmsSettings.LOGGER.warn(
                "Could not open the world map at a claim",
                error
            );
        }
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);

        return field;
    }
}
