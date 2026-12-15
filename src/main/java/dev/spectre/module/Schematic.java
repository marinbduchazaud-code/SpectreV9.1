package dev.spectre.module;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Reads Litematica (.litematic) and Sponge (.schem, v2/v3) files into a flat list of blocks. */
final class Schematic {
    record Cell(int x, int y, int z, Block block) {}

    final List<Cell> cells = new ArrayList<>();
    int sizeX, sizeY, sizeZ;

    // ------------------------------------------------------------------ minimal NBT reader (no Minecraft API needed)

    private static Object readTag(DataInputStream in, int type) throws IOException {
        switch (type) {
            case 1: return in.readByte();
            case 2: return in.readShort();
            case 3: return in.readInt();
            case 4: return in.readLong();
            case 5: return in.readFloat();
            case 6: return in.readDouble();
            case 7: {
                byte[] b = new byte[in.readInt()];
                in.readFully(b);
                return b;
            }
            case 8: return in.readUTF();
            case 9: {
                int t = in.readUnsignedByte();
                int n = in.readInt();
                List<Object> l = new ArrayList<>(Math.max(0, n));
                for (int i = 0; i < n; i++) l.add(readTag(in, t));
                return l;
            }
            case 10: {
                Map<String, Object> m = new HashMap<>();
                while (true) {
                    int t = in.readUnsignedByte();
                    if (t == 0) break;
                    String name = in.readUTF();
                    m.put(name, readTag(in, t));
                }
                return m;
            }
            case 11: {
                int[] a = new int[in.readInt()];
                for (int i = 0; i < a.length; i++) a[i] = in.readInt();
                return a;
            }
            case 12: {
                long[] a = new long[in.readInt()];
                for (int i = 0; i < a.length; i++) a[i] = in.readLong();
                return a;
            }
            default: throw new IOException("Unknown NBT tag " + type);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> readRoot(Path file) throws IOException {
        try (InputStream raw = new BufferedInputStream(Files.newInputStream(file))) {
            raw.mark(2);
            int b1 = raw.read(), b2 = raw.read();
            raw.reset();
            InputStream src = (b1 == 0x1f && b2 == 0x8b) ? new GZIPInputStream(raw) : raw;
            DataInputStream in = new DataInputStream(new BufferedInputStream(src));
            if (in.readUnsignedByte() != 10) throw new IOException("Not an NBT file");
            in.readUTF();
            return (Map<String, Object>) readTag(in, 10);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return o instanceof Map ? (Map<String, Object>) o : new HashMap<>();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o) {
        return o instanceof List ? (List<Object>) o : new ArrayList<>();
    }

    private static int num(Object o) {
        return o instanceof Number n ? n.intValue() : 0;
    }

    /** Block for a palette name, or null for air / unknown / second halves that the first half places by itself. */
    private static Block resolve(String name, String props) {
        if (props != null && (props.contains("half=upper") || props.contains("part=head"))) return null;
        Identifier id = Identifier.tryParse(name);
        if (id == null) return null;
        Block b = BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
        if (b == null || b.defaultBlockState().isAir()) return null;
        return b;
    }

    // ------------------------------------------------------------------ loading

    static Schematic load(Path file) throws IOException {
        String n = file.getFileName().toString().toLowerCase();
        Map<String, Object> root = readRoot(file);
        Schematic s = n.endsWith(".litematic") ? litematic(root) : sponge(root);
        s.normalize();
        return s;
    }

    private static Schematic litematic(Map<String, Object> root) {
        Schematic s = new Schematic();
        Map<String, Object> regions = map(root.get("Regions"));
        for (Object ro : regions.values()) {
            Map<String, Object> r = map(ro);
            Map<String, Object> pos = map(r.get("Position")), size = map(r.get("Size"));
            int px = num(pos.get("x")), py = num(pos.get("y")), pz = num(pos.get("z"));
            int sx = num(size.get("x")), sy = num(size.get("y")), sz = num(size.get("z"));
            int ax = Math.abs(sx), ay = Math.abs(sy), az = Math.abs(sz);
            if (ax == 0 || ay == 0 || az == 0) continue;
            int minX = sx < 0 ? px + sx + 1 : px, minY = sy < 0 ? py + sy + 1 : py, minZ = sz < 0 ? pz + sz + 1 : pz;

            List<Object> pal = list(r.get("BlockStatePalette"));
            Block[] blocks = new Block[pal.size()];
            for (int i = 0; i < pal.size(); i++) {
                Map<String, Object> e = map(pal.get(i));
                Map<String, Object> props = map(e.get("Properties"));
                StringBuilder sb = new StringBuilder();
                for (Map.Entry<String, Object> p : props.entrySet()) sb.append(p.getKey()).append('=').append(p.getValue()).append(',');
                blocks[i] = resolve(String.valueOf(e.get("Name")), sb.toString());
            }
            Object bsObj = r.get("BlockStates");
            if (!(bsObj instanceof long[] bs) || pal.isEmpty()) continue;

            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(pal.size() - 1));
            long mask = (1L << bits) - 1;
            long total = (long) ax * ay * az;
            for (long idx = 0; idx < total; idx++) {
                long start = idx * bits;
                int word = (int) (start >> 6), off = (int) (start & 63);
                if (word >= bs.length) break;
                long v;
                if (off + bits <= 64) v = (bs[word] >>> off) & mask;
                else v = ((bs[word] >>> off) | (word + 1 < bs.length ? bs[word + 1] << (64 - off) : 0L)) & mask;
                if (v >= blocks.length || blocks[(int) v] == null) continue;
                int x = (int) (idx % ax), z = (int) ((idx / ax) % az), y = (int) (idx / ((long) ax * az));
                s.cells.add(new Cell(minX + x, minY + y, minZ + z, blocks[(int) v]));
            }
        }
        return s;
    }

    private static Schematic sponge(Map<String, Object> root) {
        Schematic s = new Schematic();
        Map<String, Object> sc = root.containsKey("Schematic") ? map(root.get("Schematic")) : root;
        int w = num(sc.get("Width")), h = num(sc.get("Height")), l = num(sc.get("Length"));
        Map<String, Object> palMap;
        byte[] data;
        if (sc.containsKey("Blocks")) { // v3
            Map<String, Object> bl = map(sc.get("Blocks"));
            palMap = map(bl.get("Palette"));
            data = bl.get("Data") instanceof byte[] d ? d : new byte[0];
        } else {                        // v2
            palMap = map(sc.get("Palette"));
            data = sc.get("BlockData") instanceof byte[] d ? d : new byte[0];
        }
        int max = -1;
        for (Object v : palMap.values()) max = Math.max(max, num(v));
        Block[] blocks = new Block[max + 1];
        for (Map.Entry<String, Object> e : palMap.entrySet()) {
            String key = e.getKey();
            int br = key.indexOf('[');
            String name = br < 0 ? key : key.substring(0, br);
            String props = br < 0 ? null : key.substring(br);
            blocks[num(e.getValue())] = resolve(name, props);
        }
        int pos = 0, idx = 0;
        long total = (long) w * h * l;
        while (pos < data.length && idx < total) {
            int value = 0, shift = 0;
            while (pos < data.length) {
                int b = data[pos++];
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) break;
                shift += 7;
            }
            if (value >= 0 && value < blocks.length && blocks[value] != null) {
                int x = idx % w, z = (idx / w) % l, y = idx / (w * l);
                s.cells.add(new Cell(x, y, z, blocks[value]));
            }
            idx++;
        }
        return s;
    }

    /** Moves the minimum corner to (0, 0, 0) and computes the size. */
    private void normalize() {
        if (cells.isEmpty()) return;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (Cell c : cells) {
            minX = Math.min(minX, c.x());
            minY = Math.min(minY, c.y());
            minZ = Math.min(minZ, c.z());
            maxX = Math.max(maxX, c.x());
            maxY = Math.max(maxY, c.y());
            maxZ = Math.max(maxZ, c.z());
        }
        List<Cell> moved = new ArrayList<>(cells.size());
        for (Cell c : cells) moved.add(new Cell(c.x() - minX, c.y() - minY, c.z() - minZ, c.block()));
        cells.clear();
        cells.addAll(moved);
        sizeX = maxX - minX + 1;
        sizeY = maxY - minY + 1;
        sizeZ = maxZ - minZ + 1;
    }
}
