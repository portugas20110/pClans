package pclans.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import pclans.PClans;
import pclans.model.ClanStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class StyleMenu extends Menu {

    private static final String[] HEX = {
            "#ff5555", "#ffaa00", "#ffff55", "#55ff55", "#00aa00", "#00aaaa", "#55ffff", "#5555ff",
            "#aa00aa", "#ff55ff", "#ff7ab6", "#ffffff", "#aaaaaa", "#555555", "#aa5500", "#222222"
    };
    private static final Material[] DYES = {
            Material.RED_DYE, Material.ORANGE_DYE, Material.YELLOW_DYE, Material.LIME_DYE,
            Material.GREEN_DYE, Material.CYAN_DYE, Material.LIGHT_BLUE_DYE, Material.BLUE_DYE,
            Material.PURPLE_DYE, Material.MAGENTA_DYE, Material.PINK_DYE, Material.WHITE_DYE,
            Material.LIGHT_GRAY_DYE, Material.GRAY_DYE, Material.BROWN_DYE, Material.BLACK_DYE
    };
    private static final String[] GLASS = {
            "BLACK_STAINED_GLASS_PANE", "GRAY_STAINED_GLASS_PANE", "LIGHT_GRAY_STAINED_GLASS_PANE",
            "WHITE_STAINED_GLASS_PANE", "RED_STAINED_GLASS_PANE", "ORANGE_STAINED_GLASS_PANE",
            "YELLOW_STAINED_GLASS_PANE", "LIME_STAINED_GLASS_PANE", "GREEN_STAINED_GLASS_PANE",
            "CYAN_STAINED_GLASS_PANE", "LIGHT_BLUE_STAINED_GLASS_PANE", "BLUE_STAINED_GLASS_PANE",
            "PURPLE_STAINED_GLASS_PANE", "MAGENTA_STAINED_GLASS_PANE", "PINK_STAINED_GLASS_PANE",
            "BROWN_STAINED_GLASS_PANE", "GLASS_PANE"
    };

    private final String tag;
    private final String name;
    private final Consumer<ClanStyle> onConfirm;
    private final List<String> colors;
    private boolean bold;
    private boolean italic;
    private boolean underlined;
    private String glass;
    private int selected;

    public StyleMenu(PClans plugin, Player viewer, String tag, String name, ClanStyle initial,
                     Consumer<ClanStyle> onConfirm) {
        super(plugin, viewer);
        this.tag = tag;
        this.name = name;
        this.onConfirm = onConfirm;
        this.colors = new ArrayList<>(initial.colors());
        this.bold = initial.bold();
        this.italic = initial.italic();
        this.underlined = initial.underlined();
        this.glass = initial.glass();
    }

    private ClanStyle style() {
        return new ClanStyle(colors, bold, italic, underlined, glass);
    }

    private String single(String hex) {
        return "<color:" + hex + ">" + name + "</color>";
    }

    private Material dyeFor(String hex) {
        for (int i = 0; i < HEX.length; i++) {
            if (HEX[i].equalsIgnoreCase(hex)) {
                return DYES[i];
            }
        }
        return Material.INK_SAC;
    }

    private int glassIndex() {
        for (int i = 0; i < GLASS.length; i++) {
            if (GLASS[i].equalsIgnoreCase(glass)) {
                return i;
            }
        }
        return 0;
    }

    @Override
    protected Material glass() {
        Material material = Material.matchMaterial(glass);
        return material == null ? Material.BLACK_STAINED_GLASS_PANE : material;
    }

    @Override
    protected Component title() {
        return msg().get("menu.style.title");
    }

    @Override
    protected int size() {
        return 54;
    }

    @Override
    protected void build() {
        fill();
        ClanStyle style = style();
        set(4, icon(Material.NAME_TAG, "menu.style.preview", "tag", style.wrap(tag), "name", style.wrap(name)));

        int[] slots = row(1, ClanStyle.MAX_COLORS);
        for (int i = 0; i < ClanStyle.MAX_COLORS; i++) {
            int index = i;
            if (i < colors.size()) {
                String hex = colors.get(i);
                set(slots[i], iconBuilder(dyeFor(hex), "menu.style.slot", "index", i + 1, "hex", hex,
                        "name", single(hex)).glow(selected == i).build(), event -> {
                    if (event.isRightClick() && index > 0) {
                        colors.remove(index);
                        selected = Math.min(selected, colors.size());
                    } else {
                        selected = index;
                    }
                    refresh();
                });
            } else if (i == colors.size()) {
                set(slots[i], iconBuilder(Material.LIME_STAINED_GLASS, "menu.style.slot-empty",
                        "index", i + 1).glow(selected == i).build(), event -> {
                    selected = index;
                    refresh();
                });
            } else {
                set(slots[i], icon(Material.RED_STAINED_GLASS, "menu.style.slot-locked", "index", i + 1));
            }
        }
        int pointer = slots[Math.min(selected, ClanStyle.MAX_COLORS - 1)] + 9;
        set(pointer, icon(Material.ARROW, "menu.style.pointer", "index", selected + 1));

        int[] palette = grid(3, HEX.length, 8);
        for (int i = 0; i < HEX.length; i++) {
            String hex = HEX[i];
            set(palette[i], icon(DYES[i], "menu.style.color", "hex", hex, "name", single(hex)), event -> apply(hex));
        }

        int current = glassIndex();
        Material block = Material.matchMaterial(GLASS[current].replace("_PANE", ""));
        set(31, iconBuilder(block == null ? Material.GLASS : block, "menu.style.glass", "glass",
                msg().raw("glass." + GLASS[current]), "index", current + 1, "total", GLASS.length).glow(true).build(), event -> {
            int step = event.isRightClick() ? -1 : 1;
            glass = GLASS[Math.floorMod(glassIndex() + step, GLASS.length)];
            refresh();
        });
        set(40, icon(Material.WRITABLE_BOOK, "menu.style.custom", "index", selected + 1), event -> askHex());

        set(45, icon(Material.RED_CONCRETE, "menu.style.cancel"), event -> later(viewer::closeInventory));
        set(48, iconBuilder(Material.IRON_INGOT, "menu.style.bold", "state",
                msg().raw(bold ? "menu.common.enabled" : "menu.common.disabled")).glow(bold).build(), event -> {
            bold = !bold;
            refresh();
        });
        set(49, iconBuilder(Material.STRING, "menu.style.underlined", "state",
                msg().raw(underlined ? "menu.common.enabled" : "menu.common.disabled")).glow(underlined).build(), event -> {
            underlined = !underlined;
            refresh();
        });
        set(50, iconBuilder(Material.FEATHER, "menu.style.italic", "state",
                msg().raw(italic ? "menu.common.enabled" : "menu.common.disabled")).glow(italic).build(), event -> {
            italic = !italic;
            refresh();
        });
        set(53, icon(Material.LIME_CONCRETE, "menu.style.confirm"), event -> later(() -> {
            viewer.closeInventory();
            onConfirm.accept(style());
        }));
    }

    private void apply(String hex) {
        if (selected < colors.size()) {
            colors.set(selected, hex);
        } else if (colors.size() < ClanStyle.MAX_COLORS) {
            colors.add(hex);
        }
        refresh();
    }

    private void askHex() {
        plugin.prompts().ask(viewer, "prompt.hex", this::receiveHex);
    }

    private void receiveHex(String text) {
        String value = text.startsWith("#") ? text : "#" + text;
        if (!value.matches("#[0-9a-fA-F]{6}")) {
            msg().send(viewer, "err.invalid-hex");
            askHex();
            return;
        }
        apply(value.toLowerCase());
        open();
    }
}
