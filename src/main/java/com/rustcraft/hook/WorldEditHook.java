package com.rustcraft.hook;

import com.rustcraft.domain.model.StructureCategory;
import com.rustcraft.domain.model.StructureType;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/**
 * Reflection-based WorldEdit 7.4.6 (Paper 26.3) schematic engine:
 * - Discovers variants under schematics/small/<type>_v*.schem and schematics/monuments/<type>*.schem
 * - Supports 0/90/180/270 degree Y rotations via AffineTransform
 * - Preserves natural surroundings via minecraft:structure_void source mask while carving explicit air
 * - Captures and restores undo snapshots (.schem) for /rustcraft structure undo
 * - Supports throttled multi-tick sliced pasting for large monuments on 2 vCPU servers
 */
public class WorldEditHook {

    public record PasteBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        public int width() { return maxX - minX + 1; }
        public int height() { return maxY - minY + 1; }
        public int length() { return maxZ - minZ + 1; }
    }

    public record SchematicEntry(StructureType type, String variant, File file) {}

    public record RotatedFootprint(int minOffX, int minOffY, int minOffZ, int maxOffX, int maxOffY, int maxOffZ) {
        public int halfSpanX() { return Math.max(Math.abs(minOffX), Math.abs(maxOffX)); }
        public int halfSpanZ() { return Math.max(Math.abs(minOffZ), Math.abs(maxOffZ)); }
    }

    private final JavaPlugin plugin;
    private final Logger logger;
    private final File schematicsDir;
    private final File smallDir;
    private final File monumentsDir;
    private final File undoDir;

    private final Map<StructureType, List<SchematicEntry>> variantCache = new ConcurrentHashMap<>();
    private final Map<String, Object> clipboardCache = new ConcurrentHashMap<>();
    private boolean available = false;

    public WorldEditHook(JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.schematicsDir = new File(plugin.getDataFolder(), "schematics");
        this.smallDir = new File(schematicsDir, "small");
        this.monumentsDir = new File(schematicsDir, "monuments");
        this.undoDir = new File(schematicsDir, "undo");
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
            Class.forName("com.sk89q.worldedit.math.transform.AffineTransform");
            ensureDirectories();
            this.available = true;
            reloadSchematics();
            return true;
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldEdit] Incompatible WorldEdit API detected.", t);
            this.available = false;
            return false;
        }
    }

    private void ensureDirectories() {
        schematicsDir.mkdirs();
        smallDir.mkdirs();
        monumentsDir.mkdirs();
        undoDir.mkdirs();

        File readme = new File(schematicsDir, "README.txt");
        if (!readme.exists()) {
            try {
                Files.writeString(readme.toPath(),
                        "PipirodMC / RustCraft+ Schematics (WorldEdit 7.4.6 / Paper 26.3)\n"
                                + "  small/<tipo>_v1.schem .. _v3.schem  (gas_station, convoy_truck, crashed_heli, abandoned_camp, watchtower, supply_depot)\n"
                                + "  monuments/<tipo>.schem              (military_base, hospital, abandoned_mine, ruined_city, underground_bunker)\n"
                                + "  undo/undo_<id>.schem                (snapshots automáticos para /rc structure undo)\n\n"
                                + "Marcadores de cofres dentro del .schem:\n"
                                + "  LIME_GLAZED_TERRACOTTA    -> COMMON\n"
                                + "  PINK_GLAZED_TERRACOTTA    -> MEDICAL\n"
                                + "  ORANGE_GLAZED_TERRACOTTA  -> MILITARY\n"
                                + "  MAGENTA_GLAZED_TERRACOTTA -> ELITE\n"
                                + "  o carteles con [LOOT:COMMON|MEDICAL|MILITARY|ELITE] en la linea 1.\n",
                        StandardCharsets.UTF_8);
            } catch (IOException ignored) {}
        }
    }

    public boolean isAvailable() {
        return available;
    }

    public File getUndoDirectory() {
        return undoDir;
    }

    /**
     * Scans small/, monuments/, and legacy root directory to refresh schematic variants & clears clipboard cache.
     */
    public void reloadSchematics() {
        variantCache.clear();
        clipboardCache.clear();
        if (!available) return;

        ensureDirectories();
        for (StructureType type : StructureType.values()) {
            List<SchematicEntry> found = new ArrayList<>();
            File primaryDir = type.getCategory() == StructureCategory.SMALL ? smallDir : monumentsDir;
            scanDirForType(primaryDir, type, found);
            // Also check subdirectory monuments/<type>/ for modular monuments
            File subDir = new File(primaryDir, type.getKey());
            if (subDir.isDirectory()) {
                scanDirForType(subDir, type, found);
            }
            // Legacy root fallback: schematics/<type>.schem
            if (found.isEmpty()) {
                scanDirForType(schematicsDir, type, found);
            }
            found.sort(Comparator.comparing(SchematicEntry::variant));
            if (!found.isEmpty()) {
                variantCache.put(type, Collections.unmodifiableList(found));
            }
        }
    }

    private void scanDirForType(File dir, StructureType type, List<SchematicEntry> out) {
        if (!dir.isDirectory()) return;
        File[] files = dir.listFiles((d, name) -> {
            String low = name.toLowerCase(Locale.ROOT);
            return low.endsWith(".schem") || low.endsWith(".schematic");
        });
        if (files == null) return;
        String key = type.getKey();
        for (File f : files) {
            String stem = stripExtension(f.getName()).toLowerCase(Locale.ROOT);
            if (stem.equals(key)) {
                out.add(new SchematicEntry(type, "default", f));
            } else if (stem.startsWith(key + "_")) {
                String variant = stem.substring(key.length() + 1);
                out.add(new SchematicEntry(type, variant, f));
            }
        }
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    public List<SchematicEntry> getVariants(StructureType type) {
        if (type == null) return List.of();
        return variantCache.getOrDefault(type, List.of());
    }

    public boolean hasSchematicsFor(StructureType type) {
        return !getVariants(type).isEmpty();
    }

    public SchematicEntry pickSchematic(StructureType type, String requestedVariant, RandomGenerator rng) {
        List<SchematicEntry> entries = getVariants(type);
        if (entries.isEmpty()) return null;
        if (requestedVariant != null && !requestedVariant.isBlank() && !requestedVariant.equalsIgnoreCase("random")) {
            for (SchematicEntry e : entries) {
                if (e.variant().equalsIgnoreCase(requestedVariant)) {
                    return e;
                }
            }
            return null;
        }
        return entries.get(rng.nextInt(entries.size()));
    }

    public int countInstalledSchematics() {
        int total = 0;
        for (List<SchematicEntry> list : variantCache.values()) {
            total += list.size();
        }
        return total;
    }

    /**
     * Loads and caches a WorldEdit Clipboard for the given schematic file.
     */
    private Object loadClipboard(File file) throws Exception {
        String key = file.getAbsolutePath() + ":" + file.lastModified();
        Object cached = clipboardCache.get(key);
        if (cached != null) return cached;

        Class<?> formatsCls = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats");
        Class<?> formatInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat");
        Class<?> readerInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardReader");
        Method findByFile = formatsCls.getMethod("findByFile", File.class);
        Object format = findByFile.invoke(null, file);
        if (format == null) return null;

        Method getReader = formatInterface.getMethod("getReader", java.io.InputStream.class);
        Method readMethod = readerInterface.getMethod("read");
        Object clipboard;
        try (FileInputStream fis = new FileInputStream(file);
             AutoCloseable reader = (AutoCloseable) getReader.invoke(format, fis)) {
            clipboard = readMethod.invoke(reader);
        }
        if (clipboard != null) {
            clipboardCache.put(key, clipboard);
        }
        return clipboard;
    }

    /**
     * Computes exact relative bounding offsets after rotating a schematic by 0/90/180/270 degrees around Y.
     */
    public RotatedFootprint getRotatedFootprint(File file, int rotationDegrees) {
        if (!available || file == null || !file.isFile()) return null;
        try {
            Object clipboard = loadClipboard(file);
            if (clipboard == null) return null;
            return computeRotatedFootprint(clipboard, normalizeRotation(rotationDegrees));
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldEdit] Failed to compute footprint for " + file.getName(), t);
            return null;
        }
    }

    private RotatedFootprint computeRotatedFootprint(Object clipboard, int rotationDegrees) throws Exception {
        Class<?> clipboardInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.Clipboard");
        Class<?> bv3Cls = Class.forName("com.sk89q.worldedit.math.BlockVector3");

        Object minPt = clipboardInterface.getMethod("getMinimumPoint").invoke(clipboard);
        Object maxPt = clipboardInterface.getMethod("getMaximumPoint").invoke(clipboard);
        Object origin = clipboardInterface.getMethod("getOrigin").invoke(clipboard);

        int ox = (int) bv3Cls.getMethod("x").invoke(origin);
        int oy = (int) bv3Cls.getMethod("y").invoke(origin);
        int oz = (int) bv3Cls.getMethod("z").invoke(origin);

        int rMinX = (int) bv3Cls.getMethod("x").invoke(minPt) - ox;
        int rMinY = (int) bv3Cls.getMethod("y").invoke(minPt) - oy;
        int rMinZ = (int) bv3Cls.getMethod("z").invoke(minPt) - oz;

        int rMaxX = (int) bv3Cls.getMethod("x").invoke(maxPt) - ox;
        int rMaxY = (int) bv3Cls.getMethod("y").invoke(maxPt) - oy;
        int rMaxZ = (int) bv3Cls.getMethod("z").invoke(maxPt) - oz;

        int[] xs = {rMinX, rMaxX};
        int[] zs = {rMinZ, rMaxZ};
        int outMinX = Integer.MAX_VALUE, outMaxX = Integer.MIN_VALUE;
        int outMinZ = Integer.MAX_VALUE, outMaxZ = Integer.MIN_VALUE;

        for (int cx : xs) {
            for (int cz : zs) {
                int[] rot = rotateXZ(cx, cz, rotationDegrees);
                outMinX = Math.min(outMinX, rot[0]);
                outMaxX = Math.max(outMaxX, rot[0]);
                outMinZ = Math.min(outMinZ, rot[1]);
                outMaxZ = Math.max(outMaxZ, rot[1]);
            }
        }
        return new RotatedFootprint(outMinX, rMinY, outMinZ, outMaxX, rMaxY, outMaxZ);
    }

    /**
     * Matches WorldEdit's AffineTransform.rotateY(-deg) clockwise rotation around +Y when viewed from above.
     * For deg=90: (x, z) -> (-z, x); deg=180: (-x, -z); deg=270: (z, -x).
     */
    public static int[] rotateXZ(int x, int z, int clockwiseDegrees) {
        return switch (normalizeRotation(clockwiseDegrees)) {
            case 90 -> new int[]{-z, x};
            case 180 -> new int[]{-x, -z};
            case 270 -> new int[]{z, -x};
            default -> new int[]{x, z};
        };
    }

    public static int normalizeRotation(int degrees) {
        int m = ((degrees % 360) + 360) % 360;
        if (m >= 315 || m < 45) return 0;
        if (m < 135) return 90;
        if (m < 225) return 180;
        return 270;
    }

    /**
     * Pastes a schematic synchronously (ideal for Block 1 small structures <= 20x20).
     * Skips minecraft:structure_void via source mask while pasting explicit minecraft:air.
     */
    public PasteBounds pasteStructure(File file, World world, int x, int y, int z, int rotationDegrees) {
        if (!available || world == null || file == null || !file.isFile()) return null;
        int rot = normalizeRotation(rotationDegrees);

        try {
            Object clipboard = loadClipboard(file);
            if (clipboard == null) return null;

            RotatedFootprint fp = computeRotatedFootprint(clipboard, rot);

            Class<?> bukkitAdapterCls = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = bukkitAdapterCls.getMethod("adapt", World.class).invoke(null, world);

            Class<?> weCls = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object weInstance = weCls.getMethod("getInstance").invoke(null);
            Class<?> weWorldInterface = Class.forName("com.sk89q.worldedit.world.World");
            Object editSession = weCls.getMethod("newEditSession", weWorldInterface).invoke(weInstance, weWorld);

            Class<?> clipboardInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.Clipboard");
            Class<?> holderCls = Class.forName("com.sk89q.worldedit.session.ClipboardHolder");
            Object holder = holderCls.getConstructor(clipboardInterface).newInstance(clipboard);

            if (rot != 0) {
                Class<?> affineCls = Class.forName("com.sk89q.worldedit.math.transform.AffineTransform");
                Class<?> transformInterface = Class.forName("com.sk89q.worldedit.math.transform.Transform");
                Object transform = affineCls.getConstructor().newInstance();
                // WorldEdit rotateY is counter-clockwise; negate for clockwise rotation matching rotateXZ()
                transform = affineCls.getMethod("rotateY", double.class).invoke(transform, (double) -rot);
                holderCls.getMethod("setTransform", transformInterface).invoke(holder, transform);
            }

            Class<?> extentInterface = Class.forName("com.sk89q.worldedit.extent.Extent");
            Class<?> pasteBuilderCls = Class.forName("com.sk89q.worldedit.session.PasteBuilder");
            Object pasteBuilder = holderCls.getMethod("createPaste", extentInterface).invoke(holder, editSession);

            Class<?> bv3Cls = Class.forName("com.sk89q.worldedit.math.BlockVector3");
            Object targetVec = bv3Cls.getMethod("at", int.class, int.class, int.class).invoke(null, x, y, z);

            pasteBuilderCls.getMethod("to", bv3Cls).invoke(pasteBuilder, targetVec);
            pasteBuilderCls.getMethod("ignoreAirBlocks", boolean.class).invoke(pasteBuilder, false);

            // Apply negated BlockTypeMask for minecraft:structure_void so outdoor terrain is untouched
            Object voidSkipMask = createSkipStructureVoidMask(clipboard);
            if (voidSkipMask != null) {
                Class<?> maskInterface = Class.forName("com.sk89q.worldedit.function.mask.Mask");
                pasteBuilderCls.getMethod("maskSource", maskInterface).invoke(pasteBuilder, voidSkipMask);
            }

            Object operation = pasteBuilderCls.getMethod("build").invoke(pasteBuilder);
            Class<?> operationsCls = Class.forName("com.sk89q.worldedit.function.operation.Operations");
            Class<?> operationInterface = Class.forName("com.sk89q.worldedit.function.operation.Operation");
            try (AutoCloseable closable = (AutoCloseable) editSession) {
                operationsCls.getMethod("complete", operationInterface).invoke(null, operation);
            }

            return new PasteBounds(
                    x + fp.minOffX(),
                    Math.max(world.getMinHeight(), y + fp.minOffY()),
                    z + fp.minOffZ(),
                    x + fp.maxOffX(),
                    Math.min(world.getMaxHeight() - 1, y + fp.maxOffY()),
                    z + fp.maxOffZ()
            );
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldEdit] Failed to paste schematic " + file.getName(), t);
            return null;
        }
    }

    /**
     * Pastes a large monument schematic over multiple ticks (chunked/sliced) to keep 2 vCPU MSPT flat.
     * Calls onComplete on the main thread with exact PasteBounds once finished (or null on failure).
     */
    public void pasteStructureSliced(File file, World world, int x, int y, int z, int rotationDegrees,
                                     int blocksPerTick, Consumer<PasteBounds> onComplete) {
        if (!available || world == null || file == null || !file.isFile()) {
            if (onComplete != null) onComplete.accept(null);
            return;
        }
        int rot = normalizeRotation(rotationDegrees);

        try {
            Object clipboard = loadClipboard(file);
            if (clipboard == null) {
                if (onComplete != null) onComplete.accept(null);
                return;
            }
            RotatedFootprint fp = computeRotatedFootprint(clipboard, rot);
            PasteBounds bounds = new PasteBounds(
                    x + fp.minOffX(),
                    Math.max(world.getMinHeight(), y + fp.minOffY()),
                    z + fp.minOffZ(),
                    x + fp.maxOffX(),
                    Math.min(world.getMaxHeight() - 1, y + fp.maxOffY()),
                    z + fp.maxOffZ()
            );

            // For small structures (<= blocksPerTick * 2), paste synchronously in one shot
            long totalVol = (long) bounds.width() * bounds.height() * bounds.length();
            if (totalVol <= (long) Math.max(1000, blocksPerTick) * 2L) {
                PasteBounds done = pasteStructure(file, world, x, y, z, rot);
                if (onComplete != null) onComplete.accept(done);
                return;
            }

            // Prepare transformed clipboard extent via ClipboardHolder + FlattenedClipboardTransform or direct slice loop
            Class<?> clipboardInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.Clipboard");
            Class<?> bv3Cls = Class.forName("com.sk89q.worldedit.math.BlockVector3");
            Method bv3At = bv3Cls.getMethod("at", int.class, int.class, int.class);
            Method getMin = clipboardInterface.getMethod("getMinimumPoint");
            Method getMax = clipboardInterface.getMethod("getMaximumPoint");
            Method getOrigin = clipboardInterface.getMethod("getOrigin");
            Method getFullBlock = clipboardInterface.getMethod("getFullBlock", bv3Cls);

            Object cMin = getMin.invoke(clipboard);
            Object cMax = getMax.invoke(clipboard);
            Object cOrigin = getOrigin.invoke(clipboard);

            int minX = (int) bv3Cls.getMethod("x").invoke(cMin);
            int minY = (int) bv3Cls.getMethod("y").invoke(cMin);
            int minZ = (int) bv3Cls.getMethod("z").invoke(cMin);
            int maxX = (int) bv3Cls.getMethod("x").invoke(cMax);
            int maxY = (int) bv3Cls.getMethod("y").invoke(cMax);
            int maxZ = (int) bv3Cls.getMethod("z").invoke(cMax);
            int ox = (int) bv3Cls.getMethod("x").invoke(cOrigin);
            int oy = (int) bv3Cls.getMethod("y").invoke(cOrigin);
            int oz = (int) bv3Cls.getMethod("z").invoke(cOrigin);

            // Pre-collect non-structure_void coordinates in slices of Z columns
            int sliceWidth = Math.max(1, Math.min(16, Math.max(1, blocksPerTick / Math.max(1, (maxY - minY + 1) * (maxX - minX + 1)))));
            List<int[]> zRanges = new ArrayList<>();
            for (int sz = minZ; sz <= maxZ; sz += sliceWidth) {
                zRanges.add(new int[]{sz, Math.min(maxZ, sz + sliceWidth - 1)});
            }

            Class<?> bukkitAdapterCls = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = bukkitAdapterCls.getMethod("adapt", World.class).invoke(null, world);
            Class<?> weCls = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object weInstance = weCls.getMethod("getInstance").invoke(null);
            Class<?> weWorldInterface = Class.forName("com.sk89q.worldedit.world.World");
            Method newEditSession = weCls.getMethod("newEditSession", weWorldInterface);

            Class<?> baseBlockCls = Class.forName("com.sk89q.worldedit.world.block.BaseBlock");
            Class<?> blockStateHolderCls = Class.forName("com.sk89q.worldedit.world.block.BlockStateHolder");
            Class<?> blockTypesCls = Class.forName("com.sk89q.worldedit.world.block.BlockTypes");
            Object structureVoidType = blockTypesCls.getField("STRUCTURE_VOID").get(null);
            Method getBlockType = blockStateHolderCls.getMethod("getBlockType");

            // Optional rotation transform for block states (stairs, doors, glazed terracotta facing, etc.)
            Object blockTransform = null;
            Method transformMethod = null;
            if (rot != 0) {
                Class<?> affineCls = Class.forName("com.sk89q.worldedit.math.transform.AffineTransform");
                blockTransform = affineCls.getConstructor().newInstance();
                blockTransform = affineCls.getMethod("rotateY", double.class).invoke(blockTransform, (double) -rot);
                Class<?> transformHelperCls = Class.forName("com.sk89q.worldedit.extent.transform.BlockTransformExtent");
                Class<?> transformInterface = Class.forName("com.sk89q.worldedit.math.transform.Transform");
                transformMethod = transformHelperCls.getMethod("transform", baseBlockCls, transformInterface);
            }

            final Object finalTransform = blockTransform;
            final Method finalTransformMethod = transformMethod;
            final int budget = Math.max(500, blocksPerTick);
            final Class<?> editSessionCls = Class.forName("com.sk89q.worldedit.EditSession");
            final Method setBlockMethod = editSessionCls.getMethod("setBlock", bv3Cls, blockStateHolderCls);

            // Ensure all overlapping chunks are loaded before sliced editing begins
            int minChunkX = Math.floorDiv(bounds.minX(), 16);
            int maxChunkX = Math.floorDiv(bounds.maxX(), 16);
            int minChunkZ = Math.floorDiv(bounds.minZ(), 16);
            int maxChunkZ = Math.floorDiv(bounds.maxZ(), 16);
            for (int lcx = minChunkX; lcx <= maxChunkX; lcx++) {
                for (int lcz = minChunkZ; lcz <= maxChunkZ; lcz++) {
                    world.getChunkAt(lcx, lcz);
                }
            }

            new BukkitRunnable() {
                int rangeIdx = 0;

                @Override
                public void run() {
                    long startNs = System.nanoTime();
                    int placedThisTick = 0;

                    try (AutoCloseable editSession = (AutoCloseable) newEditSession.invoke(weInstance, weWorld)) {

                        while (rangeIdx < zRanges.size()) {
                            int[] zr = zRanges.get(rangeIdx++);
                            for (int cz = zr[0]; cz <= zr[1]; cz++) {
                                for (int cx = minX; cx <= maxX; cx++) {
                                    int[] rotXZ = rotateXZ(cx - ox, cz - oz, rot);
                                    int wx = x + rotXZ[0];
                                    int wz = z + rotXZ[1];
                                    for (int cy = minY; cy <= maxY; cy++) {
                                        int wy = y + (cy - oy);
                                        if (wy < world.getMinHeight() || wy >= world.getMaxHeight()) continue;
                                        Object srcPos = bv3At.invoke(null, cx, cy, cz);
                                        Object block = getFullBlock.invoke(clipboard, srcPos);
                                        if (structureVoidType != null && structureVoidType.equals(getBlockType.invoke(block))) {
                                            continue;
                                        }
                                        if (finalTransform != null && finalTransformMethod != null) {
                                            block = finalTransformMethod.invoke(null, block, finalTransform);
                                        }
                                        Object dstPos = bv3At.invoke(null, wx, wy, wz);
                                        setBlockMethod.invoke(editSession, dstPos, block);
                                        placedThisTick++;
                                    }
                                }
                            }
                            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
                            if (placedThisTick >= budget || elapsedMs >= 12L) {
                                break;
                            }
                        }
                    } catch (Throwable t) {
                        logger.log(Level.WARNING, "[WorldEdit] Sliced paste error for " + file.getName(), t);
                        cancel();
                        if (onComplete != null) onComplete.accept(null);
                        return;
                    }

                    if (rangeIdx >= zRanges.size()) {
                        cancel();
                        // Force chunk packet sync to nearby clients so no chunk strip ever desyncs visually
                        for (int rcx = minChunkX; rcx <= maxChunkX; rcx++) {
                            for (int rcz = minChunkZ; rcz <= maxChunkZ; rcz++) {
                                world.refreshChunk(rcx, rcz);
                            }
                        }
                        if (onComplete != null) onComplete.accept(bounds);
                    }
                }
            }.runTaskTimer(plugin, 1L, 1L);

        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldEdit] Failed to start sliced paste for " + file.getName(), t);
            if (onComplete != null) onComplete.accept(null);
        }
    }

    /**
     * Captures the existing world terrain in `bounds` into a .schem file for clean /rc structure undo.
     */
    public boolean saveRegionBackup(World world, PasteBounds bounds, int originX, int originY, int originZ, File outFile) {
        if (!available || world == null || bounds == null || outFile == null) return false;
        try {
            if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();

            Class<?> bv3Cls = Class.forName("com.sk89q.worldedit.math.BlockVector3");
            Method at = bv3Cls.getMethod("at", int.class, int.class, int.class);
            Object minV = at.invoke(null, bounds.minX(), bounds.minY(), bounds.minZ());
            Object maxV = at.invoke(null, bounds.maxX(), bounds.maxY(), bounds.maxZ());
            Object origV = at.invoke(null, originX, originY, originZ);

            Class<?> cuboidCls = Class.forName("com.sk89q.worldedit.regions.CuboidRegion");
            Class<?> regionInterface = Class.forName("com.sk89q.worldedit.regions.Region");
            Class<?> weWorldInterface = Class.forName("com.sk89q.worldedit.world.World");

            Class<?> bukkitAdapterCls = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Object weWorld = bukkitAdapterCls.getMethod("adapt", World.class).invoke(null, world);

            Object region = cuboidCls.getConstructor(weWorldInterface, bv3Cls, bv3Cls).newInstance(weWorld, minV, maxV);
            Class<?> clipboardCls = Class.forName("com.sk89q.worldedit.extent.clipboard.BlockArrayClipboard");
            Object clipboard = clipboardCls.getConstructor(regionInterface).newInstance(region);
            clipboardCls.getMethod("setOrigin", bv3Cls).invoke(clipboard, origV);

            Class<?> weCls = Class.forName("com.sk89q.worldedit.WorldEdit");
            Object weInstance = weCls.getMethod("getInstance").invoke(null);
            Object editSession = weCls.getMethod("newEditSession", weWorldInterface).invoke(weInstance, weWorld);

            Class<?> extentInterface = Class.forName("com.sk89q.worldedit.extent.Extent");
            Class<?> copyCls = Class.forName("com.sk89q.worldedit.function.operation.ForwardExtentCopy");
            Object copy = copyCls.getConstructor(extentInterface, regionInterface, extentInterface, bv3Cls)
                    .newInstance(editSession, region, clipboard, minV);

            Class<?> operationsCls = Class.forName("com.sk89q.worldedit.function.operation.Operations");
            Class<?> operationInterface = Class.forName("com.sk89q.worldedit.function.operation.Operation");
            try (AutoCloseable closable = (AutoCloseable) editSession) {
                operationsCls.getMethod("complete", operationInterface).invoke(null, copy);
            }

            Class<?> builtInCls = Class.forName("com.sk89q.worldedit.extent.clipboard.io.BuiltInClipboardFormat");
            Class<?> formatInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat");
            Class<?> writerInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardWriter");
            Object fmt;
            try {
                fmt = Enum.valueOf((Class<Enum>) builtInCls, "SPONGE_V3_SCHEMATIC");
            } catch (IllegalArgumentException e) {
                fmt = Enum.valueOf((Class<Enum>) builtInCls, "SPONGE_SCHEMATIC");
            }
            Method getWriter = formatInterface.getMethod("getWriter", java.io.OutputStream.class);
            Class<?> clipboardInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.Clipboard");
            Method writeMethod = writerInterface.getMethod("write", clipboardInterface);
            try (FileOutputStream fos = new FileOutputStream(outFile);
                 AutoCloseable writer = (AutoCloseable) getWriter.invoke(fmt, fos)) {
                writeMethod.invoke(writer, clipboard);
            }
            return true;
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldEdit] Failed to save undo snapshot " + outFile.getName(), t);
            return false;
        }
    }

    /**
     * Restores an undo snapshot (.schem) verbatim, including air blocks, to revert a pasted structure.
     */
    public boolean restoreRegionBackup(World world, File undoFile, int originX, int originY, int originZ) {
        if (!available || world == null || undoFile == null || !undoFile.isFile()) return false;
        try {
            Class<?> formatsCls = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats");
            Class<?> formatInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat");
            Class<?> readerInterface = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardReader");
            Object format = formatsCls.getMethod("findByFile", File.class).invoke(null, undoFile);
            if (format == null) return false;

            Object clipboard;
            try (FileInputStream fis = new FileInputStream(undoFile);
                 AutoCloseable reader = (AutoCloseable) formatInterface.getMethod("getReader", java.io.InputStream.class).invoke(format, fis)) {
                clipboard = readerInterface.getMethod("read").invoke(reader);
            }
            if (clipboard == null) return false;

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
            Class<?> pasteBuilderCls = Class.forName("com.sk89q.worldedit.session.PasteBuilder");
            Object pasteBuilder = holderCls.getMethod("createPaste", extentInterface).invoke(holder, editSession);

            Class<?> bv3Cls = Class.forName("com.sk89q.worldedit.math.BlockVector3");
            Object targetVec = bv3Cls.getMethod("at", int.class, int.class, int.class).invoke(null, originX, originY, originZ);
            pasteBuilderCls.getMethod("to", bv3Cls).invoke(pasteBuilder, targetVec);
            pasteBuilderCls.getMethod("ignoreAirBlocks", boolean.class).invoke(pasteBuilder, false);
            Object operation = pasteBuilderCls.getMethod("build").invoke(pasteBuilder);

            Class<?> operationsCls = Class.forName("com.sk89q.worldedit.function.operation.Operations");
            Class<?> operationInterface = Class.forName("com.sk89q.worldedit.function.operation.Operation");
            try (AutoCloseable closable = (AutoCloseable) editSession) {
                operationsCls.getMethod("complete", operationInterface).invoke(null, operation);
            }
            return true;
        } catch (Throwable t) {
            logger.log(Level.WARNING, "[WorldEdit] Failed to restore undo backup " + undoFile.getName(), t);
            return false;
        }
    }

    private Object createSkipStructureVoidMask(Object clipboard) {
        try {
            Class<?> blockTypesCls = Class.forName("com.sk89q.worldedit.world.block.BlockTypes");
            Object structureVoid = blockTypesCls.getField("STRUCTURE_VOID").get(null);
            if (structureVoid == null) return null;

            Class<?> extentInterface = Class.forName("com.sk89q.worldedit.extent.Extent");
            Class<?> blockTypeCls = Class.forName("com.sk89q.worldedit.world.block.BlockType");
            Class<?> btMaskCls = Class.forName("com.sk89q.worldedit.function.mask.BlockTypeMask");
            Object array = java.lang.reflect.Array.newInstance(blockTypeCls, 1);
            java.lang.reflect.Array.set(array, 0, structureVoid);
            Constructor<?> ctor = btMaskCls.getConstructor(extentInterface, array.getClass());
            Object voidMask = ctor.newInstance(clipboard, array);

            Class<?> masksCls = Class.forName("com.sk89q.worldedit.function.mask.Masks");
            Class<?> maskInterface = Class.forName("com.sk89q.worldedit.function.mask.Mask");
            return masksCls.getMethod("negate", maskInterface).invoke(null, voidMask);
        } catch (Throwable t) {
            logger.log(Level.FINE, "[WorldEdit] Could not build structure_void mask: " + t.getMessage());
            return null;
        }
    }
}
