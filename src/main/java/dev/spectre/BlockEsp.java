package dev.spectre;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.spectre.module.BaseFinderModule;
import dev.spectre.module.BlockEspModule;
import dev.spectre.module.EntityEspModule;
import dev.spectre.module.FreecamModule;
import dev.spectre.module.SchematicModule;
import dev.spectre.module.TracersModule;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.function.Predicate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Block ESP for 1.21.11. Rendering follows the Fabric docs' "Rendering in the World"
 * custom render pipeline pattern: a copy of DEBUG_FILLED_BOX with the depth test disabled.
 */
public final class BlockEsp {
    private record Target(BlockPos pos, int rgb) {}

    private static final int MAX_TARGETS = 1500;
    private static final int SCAN_INTERVAL_TICKS = 20;
    private static final float EDGE = 0.03f;

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(SpectreClient.MOD_ID, "pipeline/esp_through_walls"))
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build());

    private static final ByteBufferBuilder ALLOCATOR = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private static int boxCount;
    private static BufferBuilder buffer;
    private static MappableRingBuffer vertexBuffer;

    private static boolean enabled;
    private static boolean entityEsp;
    private static boolean tracers;
    private static boolean waypoints;
    private static boolean chunkBorders;
    private static volatile List<Target> targets = List.of();
    private static Map<Block, Integer> wanted = Map.of();
    private static int builtVersion = -1;
    private static int cooldown;

    private BlockEsp() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void toggle(Minecraft mc) {
        set(mc, !enabled);
    }

    public static void set(Minecraft mc, boolean on) {
        if (on == enabled) return;
        if (on && !SpectreClient.allowed(mc)) return;
        enabled = on;
        cooldown = 0;
        if (!enabled) targets = List.of();
        SpectreClient.status(mc, "Block ESP: " + (enabled ? "ON" : "OFF"));
    }

    public static boolean isTracers() {
        return tracers;
    }

    public static void setTracers(Minecraft mc, boolean on) {
        if (on == tracers) return;
        if (on && !SpectreClient.allowed(mc)) return;
        tracers = on;
        SpectreClient.status(mc, "Tracers: " + (tracers ? "ON" : "OFF"));
    }

    public static boolean isChunkBorders() {
        return chunkBorders;
    }

    public static void setChunkBorders(Minecraft mc, boolean on) {
        if (on == chunkBorders) return;
        chunkBorders = on;
        SpectreClient.status(mc, "ChunkBorders: " + (on ? "ON" : "OFF"));
    }

    public static boolean isWaypoints() {
        return waypoints;
    }

    public static void setWaypoints(Minecraft mc, boolean on) {
        if (on == waypoints) return;
        waypoints = on;
        SpectreClient.status(mc, "Waypoints: " + (waypoints ? "ON" : "OFF"));
    }

    public static boolean isEntityEsp() {
        return entityEsp;
    }

    public static void setEntityEsp(Minecraft mc, boolean on) {
        if (on == entityEsp) return;
        if (on && !SpectreClient.allowed(mc)) return;
        entityEsp = on;
        SpectreClient.status(mc, "Entity ESP: " + (entityEsp ? "ON" : "OFF"));
    }

    public static void reset() {
        enabled = false;
        entityEsp = false;
        tracers = false;
        waypoints = false;
        chunkBorders = false;
        targets = List.of();
    }

    // ------------------------------------------------------------------ scanning

    private static void rebuildWanted() {
        Map<Block, Integer> map = new HashMap<>();
        for (String s : Config.blocks) {
            Identifier id = Identifier.tryParse(s);
            if (id == null) continue;
            Integer custom = Config.blockColors.get(id.toString());
            int rgb = custom != null ? custom : defaultColor(id);
            BuiltInRegistries.BLOCK.getOptional(id).ifPresent(b -> map.put(b, rgb));
        }
        wanted = map;
        builtVersion = Config.version;
    }

    /** Default ESP color of a block (used until the user picks one in the menu). */
    public static int defaultColor(Identifier id) {
        String p = id.getPath();
        if (p.contains("diamond")) return 0x33FFFF;
        if (p.contains("emerald")) return 0x33FF33;
        if (p.contains("ancient_debris")) return 0xC07040;
        if (p.contains("gold")) return 0xFFD700;
        if (p.contains("redstone")) return 0xFF2020;
        if (p.contains("lapis")) return 0x3050FF;
        if (p.equals("spawner")) return 0xAA00FF;
        float hue = (id.toString().hashCode() & 0x7FFFFFFF) % 360 / 360f;
        return Mth.hsvToRgb(hue, 0.85f, 1f);
    }

    public static void tick(Minecraft mc) {
        if (!enabled) return;
        if (mc.player == null || mc.level == null) {
            targets = List.of();
            return;
        }
        if (builtVersion == Config.version && --cooldown > 0) return;
        cooldown = SCAN_INTERVAL_TICKS;
        if (builtVersion != Config.version) rebuildWanted();

        BlockPos origin = Freecam.isEnabled()
                ? BlockPos.containing(Freecam.x, Freecam.y, Freecam.z)
                : mc.player.blockPosition();
        targets = scan(mc.level, origin);
    }

    private static List<Target> scan(ClientLevel level, BlockPos origin) {
        if (wanted.isEmpty()) return List.of();

        int r = Config.radius;
        int minX = origin.getX() - r, maxX = origin.getX() + r;
        int minZ = origin.getZ() - r, maxZ = origin.getZ() + r;

        List<Target> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        Predicate<BlockState> test = st -> wanted.containsKey(st.getBlock());

        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;

                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    if (section.hasOnlyAir() || !section.maybeHas(test)) continue;

                    int baseY = (chunk.getMinSectionY() + i) << 4;
                    for (int lx = 0; lx < 16; lx++) {
                        int x = (cx << 4) + lx;
                        if (x < minX || x > maxX) continue;
                        for (int lz = 0; lz < 16; lz++) {
                            int z = (cz << 4) + lz;
                            if (z < minZ || z > maxZ) continue;
                            for (int ly = 0; ly < 16; ly++) {
                                BlockState state = section.getBlockState(lx, ly, lz);
                                Integer color = wanted.get(state.getBlock());
                                if (color != null) {
                                    m.set(x, baseY + ly, z);
                                    out.add(new Target(m.immutable(), color));
                                }
                            }
                        }
                    }
                }
            }
        }

        if (out.size() > MAX_TARGETS) {
            out.sort(Comparator.comparingDouble(t -> t.pos().distSqr(origin)));
            out = new ArrayList<>(out.subList(0, MAX_TARGETS));
        }
        return out;
    }

    // ------------------------------------------------------------------ rendering

    public static void render(WorldRenderContext context) {
        List<Target> list = targets;
        boolean blocksOn = enabled && !list.isEmpty();
        boolean fcDraw = Freecam.isEnabled();
        BaseFinderModule bf = BaseFinderModule.I;
        boolean bfOn = bf != null && bf.isEnabled();
        int[] plan = SchematicModule.previewBounds();
        if (!blocksOn && !entityEsp && !tracers && !waypoints && !chunkBorders && !fcDraw && !bfOn && plan == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        // Geometry is written relative to the camera (double precision subtraction),
        // then rotated by the pose matrix.
        PoseStack matrices = context.matrices();
        Vec3 cam = context.worldState().cameraRenderState.pos;
        Matrix4fc pose = matrices.last().pose();

        if (buffer == null) {
            buffer = new BufferBuilder(ALLOCATOR, PIPELINE.getVertexFormatMode(), PIPELINE.getVertexFormat());
        }

        float fillA = Config.fillAlpha;
        if (blocksOn) {
            for (Target t : list) {
                BlockPos p = t.pos();
                float e = 0.002f;
                float x1 = (float) (p.getX() - cam.x) - e, y1 = (float) (p.getY() - cam.y) - e, z1 = (float) (p.getZ() - cam.z) - e;
                float x2 = x1 + 1 + 2 * e, y2 = y1 + 1 + 2 * e, z2 = z1 + 1 + 2 * e;
                drawShape(pose, x1, y1, z1, x2, y2, z2, t.rgb(), fillA);
            }
        }
        BlockEspModule bm = BlockEspModule.I;
        if (blocksOn && bm != null && bm.tracers.get()) addBlockTracers(mc, pose, cam, list, bm);
        if (entityEsp) addEntities(mc, pose, cam);
        if (tracers) addTracers(mc, pose, cam);
        if (waypoints) addWaypoints(mc, pose, cam);
        if (chunkBorders) addChunkBorders(pose, cam);
        if (fcDraw) addFreecamExtras(mc, pose, cam);
        if (bfOn) addBases(mc, pose, cam, bf);
        if (plan != null) {
            drawShape(pose, (float) (plan[0] - cam.x), (float) (plan[1] - cam.y), (float) (plan[2] - cam.z),
                    (float) (plan[3] - cam.x), (float) (plan[4] - cam.y), (float) (plan[5] - cam.z), 0x40C0FF, 0.04f, true);
            for (BlockPos g : SchematicModule.ghost()) {
                float gx = (float) (g.getX() - cam.x), gy = (float) (g.getY() - cam.y), gz = (float) (g.getZ() - cam.z);
                drawShape(pose, gx + 0.1f, gy + 0.1f, gz + 0.1f, gx + 0.9f, gy + 0.9f, gz + 0.9f, 0x40C0FF, 0.14f, false);
            }
        }

        draw(mc);
    }

    // ------------------------------------------------------------------ tracers

    /** Camera basis plus the size of one screen pixel in world units at depth 1. */
    private record View(Vec3 fwd, Vec3 right, Vec3 up, double tanHalf, double pxWorld) {}

    private static View view(Minecraft mc) {
        boolean fc = Freecam.isEnabled();
        double yaw = Math.toRadians(fc ? Freecam.yaw : mc.player.getYRot());
        double pitch = Math.toRadians(fc ? Freecam.pitch : mc.player.getXRot());
        Vec3 fwd = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3 right = fwd.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1.0E-8) right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        right = right.normalize();
        Vec3 up = right.cross(fwd).normalize();
        double tanHalf = Math.tan(Math.toRadians(mc.options.fov().get()) / 2.0);
        double screenH = Math.max(1, mc.getWindow().getHeight());
        return new View(fwd, right, up, tanHalf, 2.0 * tanHalf / screenH);
    }

    private static void vert(Matrix4fc pose, Vec3 p, float r, float g, float b, float a) {
        buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
    }

    /**
     * A flat line that keeps the same thickness in screen pixels at every distance: its half-width grows with the
     * depth of each end, so it projects to a constant {@code px} pixels. Points are relative to the camera.
     */
    private static void addLine(Matrix4fc pose, View v, Vec3 a, Vec3 b, int rgb, float alpha, double px) {
        double da = a.dot(v.fwd()), db = b.dot(v.fwd());
        final double near = 0.05;
        if (da < near && db < near) return;                     // completely behind the camera
        if (da < near) {                                         // clip the part behind the camera
            a = a.add(b.subtract(a).scale((near - da) / (db - da)));
            da = near;
        } else if (db < near) {
            b = b.add(a.subtract(b).scale((near - db) / (da - db)));
            db = near;
        }
        Vec3 dir = b.subtract(a);
        Vec3 side = dir.cross(a.add(b).scale(0.5));            // perpendicular to the line, facing the camera
        if (side.lengthSqr() < 1.0E-12) side = v.right();
        side = side.normalize();

        double ha = da * v.pxWorld() * px * 0.5, hb = db * v.pxWorld() * px * 0.5;
        Vec3 a1 = a.add(side.scale(ha)), a2 = a.subtract(side.scale(ha));
        Vec3 b1 = b.add(side.scale(hb)), b2 = b.subtract(side.scale(hb));

        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, bl = (rgb & 255) / 255f;
        // both faces, so it is visible whatever the culling state
        vert(pose, a1, r, g, bl, alpha);
        vert(pose, a2, r, g, bl, alpha);
        vert(pose, b2, r, g, bl, alpha);
        vert(pose, b1, r, g, bl, alpha);
        vert(pose, b1, r, g, bl, alpha);
        vert(pose, b2, r, g, bl, alpha);
        vert(pose, a2, r, g, bl, alpha);
        vert(pose, a1, r, g, bl, alpha);
        boxCount++;
    }

    private static void addTracers(Minecraft mc, Matrix4fc pose, Vec3 cam) {
        TracersModule tm = TracersModule.I;
        if (tm == null) return;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        View v = view(mc);
        Vec3 origin = tm.originMode() == 1 ? v.fwd().add(v.up().scale(-v.tanHalf() * 0.92)) : v.fwd();
        Vec3 eyeOrigin = Freecam.isEnabled() ? new Vec3(Freecam.x, Freecam.y, Freecam.z) : mc.player.position();
        double maxDist = tm.range.get();
        float alpha = (float) tm.alpha.get();
        double px = tm.thickness.get();

        int n = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player) continue;
            if (!tm.accepts(e)) continue;
            double dist = Math.sqrt(e.distanceToSqr(eyeOrigin));
            if (dist > maxDist) continue;

            double h = switch (tm.targetMode()) {
                case 1 -> 0.0;
                case 2 -> e.getEyeHeight();
                default -> e.getBbHeight() / 2.0;
            };
            Vec3 end = e.getPosition(pt).add(0, h, 0).subtract(cam);
            addLine(pose, v, origin, end, tm.color(e, dist, n), alpha, px);
            if (++n >= 150) break;
        }
    }

    private static void addBlockTracers(Minecraft mc, Matrix4fc pose, Vec3 cam, List<Target> list, BlockEspModule bm) {
        View v = view(mc);
        Vec3 eye = Freecam.isEnabled() ? new Vec3(Freecam.x, Freecam.y, Freecam.z) : mc.player.getEyePosition();
        float alpha = (float) bm.tracerAlpha.get();
        double px = bm.tracerWidth.get();
        int max = (int) bm.tracerMax.get();

        List<Target> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingDouble(t -> t.pos().distToCenterSqr(eye.x, eye.y, eye.z)));
        int n = 0;
        for (Target t : sorted) {
            BlockPos p = t.pos();
            Vec3 end = new Vec3(p.getX() + 0.5 - cam.x, p.getY() + 0.5 - cam.y, p.getZ() + 0.5 - cam.z);
            addLine(pose, v, v.fwd(), end, t.rgb(), alpha, px);
            if (++n >= max) break;
        }
    }

    /** In freecam: outline of the targeted block and a box around your real player. */
    private static void addFreecamExtras(Minecraft mc, Matrix4fc pose, Vec3 cam) {
        BlockPos t = Freecam.target;
        if (t != null) {
            float e = 0.003f;
            float x1 = (float) (t.getX() - cam.x) - e, y1 = (float) (t.getY() - cam.y) - e, z1 = (float) (t.getZ() - cam.z) - e;
            drawShape(pose, x1, y1, z1, x1 + 1 + 2 * e, y1 + 1 + 2 * e, z1 + 1 + 2 * e, 0xFFFFFF, 0.12f, true);
        }
        FreecamModule fm = FreecamModule.I;
        if (fm != null && fm.marker.get()) {
            float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            Vec3 off = mc.player.getPosition(pt).subtract(mc.player.position());
            AABB bb = mc.player.getBoundingBox().move(off);
            drawShape(pose,
                    (float) (bb.minX - cam.x), (float) (bb.minY - cam.y), (float) (bb.minZ - cam.z),
                    (float) (bb.maxX - cam.x), (float) (bb.maxY - cam.y), (float) (bb.maxZ - cam.z),
                    0x55AAFF, 0.2f, true);
        }
    }

    /** Base finder results: red box around the detected blocks, a vertical beam and an optional tracer. */
    private static void addBases(Minecraft mc, Matrix4fc pose, Vec3 cam, BaseFinderModule bf) {
        View v = view(mc);
        for (BaseFinderModule.Base b : BaseFinderModule.bases()) {
            float x1 = (float) (b.min().getX() - cam.x), y1 = (float) (b.min().getY() - cam.y), z1 = (float) (b.min().getZ() - cam.z);
            float x2 = (float) (b.max().getX() + 1 - cam.x), y2 = (float) (b.max().getY() + 1 - cam.y), z2 = (float) (b.max().getZ() + 1 - cam.z);
            drawShape(pose, x1, y1, z1, x2, y2, z2, 0xFF3030, 0.10f, true);
            if (bf.beams.get()) {
                float cx = (float) (b.center().getX() + 0.5 - cam.x), cz = (float) (b.center().getZ() + 0.5 - cam.z);
                drawShape(pose, cx - 0.35f, (float) (-64 - cam.y), cz - 0.35f, cx + 0.35f, (float) (320 - cam.y), cz + 0.35f, 0xFF3030, 0.25f, false);
            }
            if (bf.tracersOn()) {
                Vec3 end = new Vec3(b.center().getX() + 0.5 - cam.x, b.center().getY() + 0.5 - cam.y, b.center().getZ() + 0.5 - cam.z);
                addLine(pose, v, v.fwd(), end, 0xFF3030, 0.9f, 1.0);
            }
        }
    }

    private static void addChunkBorders(Matrix4fc pose, Vec3 cam) {
        int x0 = (Mth.floor(cam.x) >> 4) << 4;
        int z0 = (Mth.floor(cam.z) >> 4) << 4;
        float yb = (float) (Mth.floor(cam.y) - 24 - cam.y);
        float yt = yb + 48f;
        float ring = (float) (Mth.floor(cam.y) - cam.y);
        float t = 0.05f;
        int rgb = 0x55AAFF;
        for (int dx = 0; dx <= 16; dx += 16) {
            for (int dz = 0; dz <= 16; dz += 16) {
                float x = (float) (x0 + dx - cam.x), z = (float) (z0 + dz - cam.z);
                drawShape(pose, x - t, yb, z - t, x + t, yt, z + t, rgb, 0.6f);
            }
        }
        for (int d = 0; d <= 16; d += 16) {
            float xa = (float) (x0 - cam.x), za = (float) (z0 - cam.z);
            drawShape(pose, xa, ring, (float) (za + d) - t, xa + 16f, ring + 0.1f, (float) (za + d) + t, rgb, 0.6f);
            drawShape(pose, (float) (xa + d) - t, ring, za, (float) (xa + d) + t, ring + 0.1f, za + 16f, rgb, 0.6f);
        }
    }

    private static void addWaypoints(Minecraft mc, Matrix4fc pose, Vec3 cam) {
        String dim = Waypoints.dim(mc);
        for (Waypoints.Wp wp : Waypoints.all()) {
            if (!wp.dim().equals(dim)) continue;
            float x1 = (float) (wp.x() + 0.35 - cam.x), z1 = (float) (wp.z() + 0.35 - cam.z);
            float y1 = (float) (wp.y() - cam.y);
            drawShape(pose, x1, y1, z1, x1 + 0.3f, y1 + 40f, z1 + 0.3f, 0xFFAA00, 0.35f);
        }
    }

    private static void drawShape(Matrix4fc pose, float x1, float y1, float z1, float x2, float y2, float z2, int rgb, float fillA) {
        drawShape(pose, x1, y1, z1, x2, y2, z2, rgb, fillA, Config.outlines);
    }

    private static void drawShape(Matrix4fc pose, float x1, float y1, float z1, float x2, float y2, float z2, int rgb, float fillA, boolean outline) {
        float r = ((rgb >> 16) & 255) / 255f;
        float g = ((rgb >> 8) & 255) / 255f;
        float b = (rgb & 255) / 255f;
        if (fillA > 0f) addBox(pose, buffer, x1, y1, z1, x2, y2, z2, r, g, b, fillA);
        if (outline) addEdges(pose, buffer, x1, y1, z1, x2, y2, z2, r, g, b);
        boxCount++;
    }

    private static void addEntities(Minecraft mc, Matrix4fc pose, Vec3 cam) {
        EntityEspModule em = EntityEspModule.I;
        if (em == null) return;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 origin = Freecam.isEnabled() ? new Vec3(Freecam.x, Freecam.y, Freecam.z) : mc.player.position();
        double max = em.range.get();
        float fill = (float) em.fill.get();
        boolean outline = em.outline.get();
        int n = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player && !Freecam.isEnabled()) continue;
            int rgb = em.colorFor(e);
            if (rgb < 0) continue;
            if (e.distanceToSqr(origin) > max * max) continue;

            Vec3 off = e.getPosition(pt).subtract(e.position());
            AABB bb = e.getBoundingBox().move(off);
            drawShape(pose,
                    (float) (bb.minX - cam.x), (float) (bb.minY - cam.y), (float) (bb.minZ - cam.z),
                    (float) (bb.maxX - cam.x), (float) (bb.maxY - cam.y), (float) (bb.maxZ - cam.z),
                    rgb, fill, outline);
            if (++n >= 300) break;
        }
    }

    private static void addEdges(Matrix4fc m, BufferBuilder bf,
                                 float x1, float y1, float z1, float x2, float y2, float z2,
                                 float r, float g, float b) {
        float t = EDGE;
        float[] ys = {y1, y2 - t};
        float[] zs = {z1, z2 - t};
        float[] xs = {x1, x2 - t};
        for (float y : ys) for (float z : zs) addBox(m, bf, x1, y, z, x2, y + t, z + t, r, g, b, 1f); // along X
        for (float x : xs) for (float z : zs) addBox(m, bf, x, y1, z, x + t, y2, z + t, r, g, b, 1f); // along Y
        for (float x : xs) for (float y : ys) addBox(m, bf, x, y, z1, x + t, y + t, z2, r, g, b, 1f); // along Z
    }

    private static void addBox(Matrix4fc m, BufferBuilder bf,
                               float minX, float minY, float minZ,
                               float maxX, float maxY, float maxZ,
                               float r, float g, float b, float a) {
        // Front
        bf.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        // Back
        bf.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        // Left
        bf.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        // Right
        bf.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        // Top
        bf.addVertex(m, minX, maxY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, maxY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, maxY, minZ).setColor(r, g, b, a);
        // Bottom
        bf.addVertex(m, minX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, minY, minZ).setColor(r, g, b, a);
        bf.addVertex(m, maxX, minY, maxZ).setColor(r, g, b, a);
        bf.addVertex(m, minX, minY, maxZ).setColor(r, g, b, a);
    }

    // ------------------------------------------------------------------ drawing phase

    private static void draw(Minecraft client) {
        MeshData built = buffer.build();
        boxCount = 0;
        if (built == null) {
            buffer = null;
            return;
        }
        MeshData.DrawState params = built.drawState();
        VertexFormat format = params.format();

        GpuBuffer vertices = upload(params, format, built);
        drawCall(client, built, params, vertices);

        vertexBuffer.rotate();
        buffer = null;
    }

    private static GpuBuffer upload(MeshData.DrawState params, VertexFormat format, MeshData built) {
        int size = params.vertexCount() * format.getVertexSize();

        if (vertexBuffer == null || vertexBuffer.size() < size) {
            if (vertexBuffer != null) vertexBuffer.close();
            vertexBuffer = new MappableRingBuffer(
                    () -> SpectreClient.MOD_ID + " esp vertex buffer",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE,
                    size);
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (GpuBuffer.MappedView view = encoder.mapBuffer(
                vertexBuffer.currentBuffer().slice(0, built.vertexBuffer().remaining()), false, true)) {
            MemoryUtil.memCopy(built.vertexBuffer(), view.data());
        }
        return vertexBuffer.currentBuffer();
    }

    private static void drawCall(Minecraft client, MeshData built, MeshData.DrawState params, GpuBuffer vertices) {
        GpuBuffer indices;
        VertexFormat.IndexType indexType;

        if (PIPELINE.getVertexFormatMode() == VertexFormat.Mode.QUADS) {
            built.sortQuads(ALLOCATOR, RenderSystem.getProjectionType().vertexSorting());
            indices = PIPELINE.getVertexFormat().uploadImmediateIndexBuffer(built.indexBuffer());
            indexType = built.drawState().indexType();
        } else {
            RenderSystem.AutoStorageIndexBuffer seq = RenderSystem.getSequentialBuffer(PIPELINE.getVertexFormatMode());
            indices = seq.getBuffer(params.indexCount());
            indexType = seq.type();
        }

        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                .writeTransform(RenderSystem.getModelViewMatrix(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);

        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> SpectreClient.MOD_ID + " esp render pass",
                client.getMainRenderTarget().getColorTextureView(),
                OptionalInt.empty(),
                client.getMainRenderTarget().getDepthTextureView(),
                OptionalDouble.empty())) {
            pass.setPipeline(PIPELINE);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indices, indexType);
            pass.drawIndexed(0, 0, params.indexCount(), 1);
        }

        built.close();
    }

    public static void close() {
        ALLOCATOR.close();
        if (vertexBuffer != null) {
            vertexBuffer.close();
            vertexBuffer = null;
        }
    }
}
