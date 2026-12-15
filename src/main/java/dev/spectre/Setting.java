package dev.spectre;

import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** A module option shown in the ClickGUI. Values live either in an existing Config field or in Config.extra. */
public abstract class Setting {
    public final String name;
    /** Setting is only shown while this returns true (lets a setting depend on another one). */
    public BooleanSupplier visible = () -> true;

    protected Setting(String name) {
        this.name = name;
    }

    public Setting when(BooleanSupplier condition) {
        this.visible = condition;
        return this;
    }

    public boolean shown() {
        return visible.getAsBoolean();
    }

    public String label() {
        return Lang.setting(name);
    }

    /** Back to the default value. */
    public void reset() {}

    // ------------------------------------------------------------------ toggle

    public static final class Bool extends Setting {
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;
        private final boolean def;

        public Bool(String name, BooleanSupplier get, Consumer<Boolean> set) {
            this(name, get, set, get.getAsBoolean());
        }

        public Bool(String name, BooleanSupplier get, Consumer<Boolean> set, boolean def) {
            super(name);
            this.get = get;
            this.set = set;
            this.def = def;
        }

        public boolean get() {
            return get.getAsBoolean();
        }

        public void set(boolean v) {
            set.accept(v);
        }

        public void toggle() {
            set.accept(!get());
        }

        @Override
        public void reset() {
            set.accept(def);
        }
    }

    // ------------------------------------------------------------------ slider

    public static final class Num extends Setting {
        public final double min, max, step;
        private final DoubleSupplier get;
        private final DoubleConsumer set;
        private final double def;
        private String unit = "";

        public Num(String name, double min, double max, double step, DoubleSupplier get, DoubleConsumer set) {
            this(name, min, max, step, get, set, get.getAsDouble());
        }

        public Num(String name, double min, double max, double step, DoubleSupplier get, DoubleConsumer set, double def) {
            super(name);
            this.min = min;
            this.max = max;
            this.step = step;
            this.get = get;
            this.set = set;
            this.def = def;
        }

        public Num unit(String u) {
            this.unit = u;
            return this;
        }

        public double get() {
            return get.getAsDouble();
        }

        public void set(double v) {
            v = Math.max(min, Math.min(max, v));
            v = Math.round(v / step) * step;
            set.accept(v);
        }

        public String text() {
            double v = get();
            return (step >= 1 ? Long.toString(Math.round(v)) : String.format("%.2f", v)) + unit;
        }

        @Override
        public void reset() {
            set.accept(def);
        }
    }

    // ------------------------------------------------------------------ list of choices

    public static final class Mode extends Setting {
        public final String[] options;
        private final IntSupplier get;
        private final IntConsumer set;
        private final int def;

        public Mode(String name, String[] options, IntSupplier get, IntConsumer set) {
            this(name, options, get, set, get.getAsInt());
        }

        public Mode(String name, String[] options, IntSupplier get, IntConsumer set, int def) {
            super(name);
            this.options = options;
            this.get = get;
            this.set = set;
            this.def = def;
        }

        public int get() {
            return Math.max(0, Math.min(options.length - 1, get.getAsInt()));
        }

        public void set(int i) {
            set.accept(Math.max(0, Math.min(options.length - 1, i)));
        }

        public void cycle(int dir) {
            int n = options.length;
            set.accept(((get() + dir) % n + n) % n);
        }

        public String current() {
            return options[get()];
        }

        @Override
        public void reset() {
            set.accept(def);
        }
    }

    // ------------------------------------------------------------------ color

    public static final class Color extends Setting {
        private final IntSupplier get;
        private final IntConsumer set;
        private final int def;

        public Color(String name, IntSupplier get, IntConsumer set, int def) {
            super(name);
            this.get = get;
            this.set = set;
            this.def = def;
        }

        /** 0xRRGGBB */
        public int rgb() {
            return get.getAsInt() & 0xFFFFFF;
        }

        public void set(int rgb) {
            set.accept(rgb & 0xFFFFFF);
        }

        @Override
        public void reset() {
            set.accept(def);
        }
    }

    // ------------------------------------------------------------------ button

    public static final class Button extends Setting {
        private final Runnable action;

        public Button(String name, Runnable action) {
            super(name);
            this.action = action;
        }

        public void run() {
            action.run();
        }
    }

    // ------------------------------------------------------------------ read-only text line

    public static final class Info extends Setting {
        private final java.util.function.Supplier<String> text;

        public Info(String name, java.util.function.Supplier<String> text) {
            super(name);
            this.text = text;
        }

        public String text() {
            return text.get();
        }
    }

    // ------------------------------------------------------------------ list of blocks (with optional colors)

    public static final class Blocks extends Setting {
        public final Set<String> ids;
        /** null when the list has no per-block colors. */
        public final Map<String, Integer> colors;
        private final Runnable changed;

        public Blocks(String name, Set<String> ids, Map<String, Integer> colors, Runnable changed) {
            super(name);
            this.ids = ids;
            this.colors = colors;
            this.changed = changed;
        }

        public void changed() {
            changed.run();
        }
    }

    // ------------------------------------------------------------------ factories bound to Config.extra

    public static Bool extraBool(String key, String name, boolean def) {
        return new Bool(name, () -> Config.extra.getOrDefault(key, def ? 1.0 : 0.0) != 0.0,
                v -> Config.extra.put(key, v ? 1.0 : 0.0), def);
    }

    public static Num extraNum(String key, String name, double def, double min, double max, double step) {
        return new Num(name, min, max, step, () -> Config.extra.getOrDefault(key, def), v -> Config.extra.put(key, v), def);
    }

    public static Mode extraMode(String key, String name, int def, String... options) {
        return new Mode(name, options, () -> (int) Math.round(Config.extra.getOrDefault(key, (double) def)),
                v -> Config.extra.put(key, (double) v), def);
    }

    public static Color extraColor(String key, String name, int def) {
        return new Color(name, () -> (int) Math.round(Config.extra.getOrDefault(key, (double) def)),
                v -> Config.extra.put(key, (double) v), def);
    }
}
