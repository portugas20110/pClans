package pclans.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record ClanStyle(List<String> colors, boolean bold, boolean italic, boolean underlined, String glass) {

    public static final int MAX_COLORS = 3;
    public static final String DEFAULT_GLASS = "BLACK_STAINED_GLASS_PANE";

    public ClanStyle(List<String> colors, boolean bold, boolean italic) {
        this(colors, bold, italic, false, DEFAULT_GLASS);
    }

    public ClanStyle(List<String> colors, boolean bold, boolean italic, String glass) {
        this(colors, bold, italic, false, glass);
    }

    public ClanStyle {
        List<String> cleaned = new ArrayList<>();
        if (colors != null) {
            for (String color : colors) {
                if (color != null && cleaned.size() < MAX_COLORS) {
                    cleaned.add(color.toLowerCase(Locale.ROOT));
                }
            }
        }
        if (cleaned.isEmpty()) {
            cleaned.add("#ffffff");
        }
        colors = List.copyOf(cleaned);
        glass = glass == null || glass.isBlank() ? DEFAULT_GLASS : glass.toUpperCase(Locale.ROOT);
    }

    public static ClanStyle defaults() {
        return new ClanStyle(List.of("#ffffff"), false, false);
    }

    public String wrap(String text) {
        StringBuilder open = new StringBuilder();
        StringBuilder close = new StringBuilder();
        boolean single = colors.stream().distinct().count() == 1;
        if (single) {
            open.append("<color:").append(colors.get(0)).append(">");
            close.insert(0, "</color>");
        } else {
            open.append("<gradient:").append(String.join(":", colors)).append(">");
            close.insert(0, "</gradient>");
        }
        if (bold) {
            open.append("<bold>");
            close.insert(0, "</bold>");
        }
        if (italic) {
            open.append("<italic>");
            close.insert(0, "</italic>");
        }
        if (underlined) {
            open.append("<underlined>");
            close.insert(0, "</underlined>");
        }
        return open + text + close;
    }
}
