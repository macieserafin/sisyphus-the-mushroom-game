package ui;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Map;

final class InventoryIcons {
    private static final Map<String,BufferedImage> ICONS=Map.of(
        "CROWN",icon(0xFFDE81,0xD29035,0x95502D,0xDE5551,
            ".....hh.....",".....hg.....","h....gg....h","hg..ghhg..hg",
            "hggghggghggg",".gghhrrhhgg.",".ghgrrrrghg.",".ggdgrrgdgg.",
            ".ddddggdddd.",".hhhhhhhhhg.",".gggggggggd.","..dddddddd.."),
        "RESIN",icon(0xE2FFF0,0x66D9D0,0x39748C,0x925AC8,
            "......hh....",".....hggg...","....hhgggd..","...hghgggd..",
            "..hggghggd..","..hggghgdd..","..hgggdgdd..","..gggdgddd..",
            "...ggdgddr..","...ddgddr...","....ddrr....",".....r......"),
        "EMBER",icon(0xFFF2A5,0xFFAC39,0xC34534,0x81274C,
            "......g.....",".....gg.....","....ghg..d..","....ghgg.d..",
            "..d.ghhgggd.",".dgghhhgggd.",".gghhhhhggd.",".gghhhhhhgd.",
            ".dgghhhhggd.","..dggggggd..","...rddddr...","....rrrr...."),
        "THREAD",icon(0xFFE198,0xCF9AF3,0x7F52A9,0x593468,
            "..hhhhhhh...","..hdddddh...","...ggghgg...","..gghgggdd..",
            "..ddggghgg..","..ggghggdd..","..dgggghgg..","..ggghggdd..",
            "...ddgggd.g.","..hhhhhhh.g.","..hdddddh.g.",".........gg."),
        "TORCH",icon(0xFFF3BD,0xFDB23B,0xC34528,0x8B522F,
            "........g...",".......gg.d.","......ghggd.",".....ghhhgg.",
            ".....dghggd.","....rrddgg..","....hgrrd...","...rgrhr....",
            "..rgr.......",".rgr........","rgr.........","rr.........."),
        "PICKAXE",icon(0x9FA68A,0x53665E,0x30251C,0x94734A,
            "....g.......",".hhhhgggg...",".gggghhhhg..",".....gggghg.",
            ".......drgg.","......dr..gg",".....dr....g","....dr......",
            "...dr.......","..dr........",".dr.........",".r.........."),
        "IRON",icon(0xEDF1EF,0xADB4C5,0x637084,0x42435C,
            "............","....hhhh....","...hggggdd..","..hggghhggd.",
            ".hgggdggggd.",".gggdhggggdr","hggdggggdddr","ggddggddgddr",
            "dddrddggddrr",".rrdddddrrr.","...rrrrrr...","............"),
        "KEY",icon(0xFFEAAA,0xE6AD4A,0x9D5728,0x77412F,
            ".......hhh..","......hgggg.",".....hg..hgd",".....hg...gd",
            ".....gg..ggd","....hhggggd.","...hggdddd..","..hggd......",
            ".hggggd.....","hggdgd......","ggggd.......",".dd.........")
    );

    private static BufferedImage icon(int light,int middle,int dark,int accent,String... rows) {
        var image=new BufferedImage(12,12,BufferedImage.TYPE_INT_ARGB);
        int[] colors={light,middle,dark,accent};
        for(int y=0;y<rows.length;y++)for(int x=0;x<rows[y].length();x++) {
            int index="hgdr".indexOf(rows[y].charAt(x));
            if(index>=0)image.setRGB(x,y,0xff000000|colors[index]);
        }
        return image;
    }

    static void draw(Graphics2D g,String id,int x,int y) {
        draw(g,id,x,y,36);
    }

    static void draw(Graphics2D g,String id,int x,int y,int size) {
        g.drawImage(ICONS.get(id),x,y,size,size,null);
    }
}
