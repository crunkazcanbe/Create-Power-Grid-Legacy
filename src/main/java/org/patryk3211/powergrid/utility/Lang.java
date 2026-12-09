package org.patryk3211.powergrid.utility;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import org.patryk3211.powergrid.PowerGrid;

import java.util.ArrayList;
import java.util.List;

/** Power Grid's Lang (catnip LangBuilder) on 1.12 text components; keys get the "powergrid." prefix like upstream. */
public final class Lang {
    private Lang() {}

    public static Builder builder() { return new Builder(); }
    public static Builder translate(String key, Object... args) { return builder().translate(key, args); }
    public static ITextComponent translateDirect(String key, Object... args) { return translate(key, args).component(); }
    public static Builder text(String literal) { return builder().text(literal); }
    public static Builder number(double n) { return builder().text(NumberFormats.formatPrecise(n)); }
    public static Builder unit(String unit) { return builder().translate("generic.unit." + unit); }

    public static List<ITextComponent> translatedOptions(String prefix, String... keys) {
        List<ITextComponent> l = new ArrayList<>();
        for (String k : keys) l.add(translate((prefix != null ? prefix + "." : "") + k).component());
        return l;
    }

    public static final class Builder {
        private ITextComponent root;

        private Builder add(ITextComponent c) {
            if (root == null) root = c; else root.appendSibling(c);
            return this;
        }

        public Builder translate(String key, Object... args) { return add(new TextComponentTranslation(PowerGrid.MOD_ID + "." + key, unwrap(args))); }
        public Builder text(String s) { return add(new TextComponentString(s)); }
        public Builder space() { return text(" "); }
        public Builder add(Builder other) { return other.root == null ? this : add(other.root); }
        public Builder component(ITextComponent c) { return add(c); }

        public Builder style(TextFormatting f) {
            if (root != null) {
                if (f.isColor()) root.getStyle().setColor(f);
                else if (f == TextFormatting.BOLD) root.getStyle().setBold(true);
                else if (f == TextFormatting.ITALIC) root.getStyle().setItalic(true);
                else if (f == TextFormatting.UNDERLINE) root.getStyle().setUnderlined(true);
                else if (f == TextFormatting.STRIKETHROUGH) root.getStyle().setStrikethrough(true);
            }
            return this;
        }

        /** goggle overlay line (Create LangBuilder#forGoggles) */
        public void forGoggles(java.util.List<String> tooltip) { forGoggles(tooltip, 0); }

        public void forGoggles(java.util.List<String> tooltip, int indent) {
            StringBuilder sb = new StringBuilder("    ");
            for (int i = 0; i < indent; i++) sb.append("  ");
            tooltip.add(sb + component().getFormattedText());
        }

        public ITextComponent component() { return root == null ? new TextComponentString("") : root; }
        public String string() { return component().getFormattedText(); }

        private static Object[] unwrap(Object[] args) {
            Object[] out = new Object[args.length];
            for (int i = 0; i < args.length; i++) out[i] = args[i] instanceof Builder ? ((Builder) args[i]).component() : args[i];
            return out;
        }
    }
}
