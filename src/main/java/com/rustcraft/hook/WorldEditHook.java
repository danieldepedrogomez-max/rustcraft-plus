package com.rustcraft.hook;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Isolated reflection-based WorldEdit / FAWE 7.x schematic pasting hook.
 * If WorldEdit is installed and a matching .schem/.schematic file exists under
 * plugins/RustCraftPlus/schematics/<structure_type>.schem, pastes it safely without
 * requiring a hard compile-time dependency on WorldEdit.
 */
public class WorldEditHook {
    public record PasteBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    private final JavaPlugin plugin;
    private final Logger logger;
    private final File schematicsDir;
    private boolean available = false;

    public WorldEditHook(JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.schematicsDir = new File(plugin.getDataFolder(), "schematics");
    }

    public boolean initialize() {
        var pm = Bukkit.getPluginManager();
        if (!pm.isPluginEnabled("WorldEdit") && !pm.isPluginEnabled("FastAsyncWorldEdit")) {
            this.available = false;
            return false;
        }

        try {
            Class.forName("com.sk89q.worldedit.WorldEdit");
            Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats");
            Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            ensureSchematicsDirectory();
            this.available = true;
            return true;
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldEdit] Incompatible WorldEdit API detected; falling back to procedural structures.", t);
            this.available = false;
            return false;
        }
    }

    private void ensureSchematicsDirectory() {
        if (!schematicsDir.exists() && schematicsDir.mkdirs()) {
            File readme = new File(schematicsDir, "README.txt");
            if (!readme.exists()) {
                try {
                    Files.writeString(readme.toPath(),
                            "Coloca aqui archivos .schem o .schematic con el nombre de la estructura en minusculas:\n"
                                    + "  watchtower.schem\n"
                                    + "  bunker.schem\n"
                                    + "  abandoned_camp.schem\n"
                                    + "  radtown_outpost.schem\n"
                                    + "  supply_depot.schem\n"
                                    + "  crashed_heli.schem\n"
                                    + "  gas_station.schem\n"
                                    + "  radar_dome.schem\n"
                                    + "  missile_silo.schem\n"
                                    + "  convoy_wreck.schem\n\n"
                                    + "Cualquier CHEST o BARREL dentro del schematic se registrara automaticamente como caja de botin.\n"
                                    + "Si falta el archivo, RustCraft+ usara su generador procedural integrado.\n",
                            StandardCharsets.UTF_8);
                } catch (IOException ignored) {}
            }
        }
    }

    public boolean isAvailable() {
        return available;
    }

    public File findSchematic(String structureTypeName) {
        if (!available || structureTypeName == null) return null;
        String base = structureTypeName.toLowerCase(Locale.ROOT);
        File schem = new File(schematicsDir, base + ".schem");
        if (schem.isFile()) return schem;
        File legacy = new File(schematicsDir, base + ".schematic");
        return legacy.isFile() ? legacy : null;
    }

    /**
     * Pastes the schematic for the given structure type at origin (world, x, y, z).
     * Returns world PasteBounds on success, or null if no schematic exists or pasting fails.
     */
    public PasteBounds tryPasteStructure(String structureTypeName, World world, int x, int y, int z) {
        if (!available || world == null) return null;
        File file = findSchematic(structureTypeName);
        if (file == null) return null;

        try {
            Class<?> formatsCls = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats");
            Method findByFile = formatsCls.getMethod("findByFile", File.class);
            Object format = findByFile.invoke(null, file);
            if (format == null) return null;

            Method getReader = format.getClass().getMethod("getReader", java.io.InputStream.class);
            Object clipboard;
            try (FileInputStream fis = new FileInputStream(file);
                 AutoCloseable reader = (AutoCloseable) getReader.invoke(format, fis)) {
                Method readMethod = reader.getClass().getMethod("read");
                clipboard = readMethod.invoke(reader);
            }
            if (clipboard == null) return null;

            Class<?> bukkitAdapterCls = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = bukkitAdapterCls.getMethod("adapt", World.class).invoke(null, world);

            Class<?> weCls = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object weInstance = weCls.getMethod("getInstance").invoke(null);
            Class<?> weWorldInterface = Class.forName("com.sk89q.worldedit.world.World");
            Object editSession = weCls.getMethod("newEditSession", weWorldInterface).invoke(weInstance, weWorld);

            Class<?> clipboardInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.Clipboard");
            Class<?> holderCls = Class.forName("com.sk89q.worldedit.session.ClipboardHolder");
            Object holder = holderCls.getConstructor(clipboardInterface).newInstance(clipboard);

            Class<?> extentInterface = Class.forName("com.sk89q.worldedit.extent.Extent");
            Object pasteBuilder = holderCls.getMethod("createPaste", extentInterface).invoke(holder, editSession);

            Class<?> blockVector3Cls = Class.forName("com.sk89q.worldedit.math.BlockVector3");
            Object targetVec = blockVector3Cls.getMethod("at", int.class, int.class, int.class).invoke(null, x, y, z);

            pasteBuilder.getClass().getMethod("to", blockVector3Cls).invoke(pasteBuilder, targetVec);
            pasteBuilder.getClass().getMethod("ignoreAirBlocks", boolean.class).invoke(pasteBuilder, true);
            Object operation = pasteBuilder.getClass().getMethod("build").invoke(pasteBuilder);

            Class<?> operationsCls = Class.forName("com.sk89q.worldedit.function.operation.Operations");
            Class<?> operationInterface = Class.forName("com.sk89q.worldedit.function.operation.Operation");
            try (AutoCloseable closableSession = (AutoCloseable) editSession) {
                operationsCls.getMethod("complete", operationInterface).invoke(null, operation);
            }

            // Compute world bounding box of pasted schematic so chests/barrels can be registered
            Object dims = clipboardInterface.getMethod("getDimensions").invoke(clipboard);
            int dx = (int) blockVector3Cls.getMethod("x").invoke(dims);
            int dy = (int) blockVector3Cls.getMethod("y").invoke(dims);
            int dz = (int) blockVector3Cls.getMethod("z").invoke(dims);

            int halfX = Math.max(8, dx);
            int halfZ = Math.max(8, dz);
            int heightY = Math.max(8, dy);
            return new PasteBounds(x - halfX, Math.max(world.getMinHeight(), y - 6), z - halfZ,
                    x + halfX, Math.min(world.getMaxHeight() - 1, y + heightY + 4), z + halfZ);
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldEdit] Failed to paste schematic " + file.getName() + "; falling back to procedural generator.", t);
            return null;
        }
    }

    public int countInstalledSchematics() {
        if (!available || !schematicsDir.isDirectory()) return 0;
        File[] files = schematicsDir.listFiles((dir, name) ->
                name.toLowerCase(Locale.ROOT).endsWith(".schem") || name.toLowerCase(Locale.ROOT).endsWith(".schematic"));
        return files != null ? files.length : 0;
    }
}
