package ui;

import main.GamePanel;
import main.GameState;
import progression.Relics.Item;
import settings.ControlSettings.Action;
import story.ChapterText;
import java.awt.*;
import java.util.Arrays;
import static java.awt.event.KeyEvent.*;

public final class InventoryMenu {
    private record Slot(String id,int count,Item relic) {}
    private static final int[] ROWS={0,2,5,7};
    private final Slot[] gear=new Slot[7], pack=new Slot[18];
    private final GamePanel gp;
    private boolean equipped;
    private int left,right;

    public InventoryMenu(GamePanel gp) { this.gp=gp; }

    public void open() {
        refresh();
        left=right=0;
        equipped=pack[0]==null && Arrays.stream(gear).anyMatch(java.util.Objects::nonNull);
        if(equipped)while(gear[left]==null)left++;
        gp.keyH.clearGameplayInput();
        gp.gameState=GameState.INVENTORY;
    }

    private void refresh() {
        Arrays.fill(gear,null);
        Arrays.fill(pack,null);
        int special=0, regular=2, next=0;
        for(Item item:Item.values())if(gp.relics.owns(item)) {
            var slot=new Slot(item.name(),1,item);
            if(gp.relics.active(item))gear[item.special?special++:regular++]=slot;
            else pack[next++]=slot;
        }
        if(gp.forest.hasPickaxe())pack[next++]=new Slot("PICKAXE",1,null);
        if(gp.forest.iron()>0)pack[next++]=new Slot("IRON",gp.forest.iron(),null);
        if(gp.narrative.hasTorch())pack[next++]=new Slot("TORCH",1,null);
        if(gp.player.hasKey>0)pack[next]=new Slot("KEY",gp.player.hasKey,null);
    }

    public int count(String id) {
        for(Slot slot:pack)if(slot!=null && slot.id.equals(id))return slot.count;
        return 0;
    }

    private Slot selected() { return equipped?gear[left]:pack[right]; }
    public int position() { return equipped?left:right; }
    public boolean onGear() { return equipped; }

    public void key(int code) {
        if(code==VK_ESCAPE || code==gp.controls.key(Action.INVENTORY)) {
            gp.keyH.clearGameplayInput();
            gp.gameState=GameState.PLAYING;
        } else if(code==VK_TAB)equipped=!equipped;
        else if(code==VK_ENTER) {
            Slot slot=selected();
            if(slot!=null && slot.relic!=null && gp.relics.toggle(slot.relic))refresh();
        } else {
            int dx=code==VK_LEFT?-1:code==VK_RIGHT?1:0;
            int dy=code==VK_UP?-1:code==VK_DOWN?1:0;
            if(equipped) {
                int row=row(left);
                int col=left-ROWS[row];
                row=Math.clamp(row+dy,0,2);
                left=Math.clamp(ROWS[row]+col+dx,ROWS[row],ROWS[row+1]-1);
            } else right=6*Math.clamp(right/6+dy,0,2)+Math.clamp(right%6+dx,0,5);
        }
    }

    private int row(int index) { return index<2?0:index<5?1:2; }

    public void draw(Graphics2D graphics) {
        Graphics2D g=(Graphics2D)graphics.create();
        try {
            g.setColor(new Color(8,5,12,190));
            g.fillRect(0,0,gp.screenWidth,gp.screenHeight);
            g.translate((gp.screenWidth-708)/2,(gp.screenHeight-498)/2);
            UiSkin.frame(g,0,0,708,498);
            text(g,"Inventory ["+gp.controls.keyName(Action.INVENTORY)+"]",30,46,22,UiSkin.GOLD);
            UiSkin.icon(g,UiSkin.Icon.MUSHROOM,300,39,2,true);
            text(g,""+gp.wallet.banked(),322,45,17,UiSkin.CREAM);
            text(g,"Level "+gp.progression.level(),437,45,16,UiSkin.CREAM);
            text(g,"XP "+gp.progression.experience()+" / "+gp.progression.experienceToNextLevel(),548,45,16,UiSkin.CREAM);
            UiSkin.divider(g,24,60,660);
            text(g,"Equipped",30,96,18,equipped?UiSkin.GOLD:UiSkin.TEXT_DIM);
            text(g,"Backpack",276,96,18,equipped?UiSkin.TEXT_DIM:UiSkin.GOLD);
            if(gp.campaign.inCombat())text(g,"View only during combat",449,96,14,UiSkin.TEXT_RED);
            for(int i=0;i<gear.length;i++) {
                int row=row(i);
                slot(g,30+69*(i-ROWS[row]),111+69*row,gear[i],equipped && left==i,i<2);
            }
            text(g,"Special",166,146,13,UiSkin.GOLD);
            text(g,"Regular",166,285,13,UiSkin.TEXT_DIM);
            for(int i=0;i<pack.length;i++)slot(g,276+69*(i%6),111+69*(i/6),pack[i],!equipped && right==i,false);
            UiSkin.inset(g,24,324,660,105);
            Slot current=selected();
            if(current==null)text(g,"Empty slot",42,356,17,UiSkin.TEXT_DIM);
            else {
                String prefix="item."+current.id+".";
                text(g,ChapterText.get(prefix+"name"),42,356,18,UiSkin.GOLD);
                description(g,ChapterText.get(prefix+"description"));
            }
            String hint="Arrows: Move    Tab: Switch    "+(gp.campaign.inCombat()?"":"Enter: Equip / Remove    ")
                    +"Esc / "+gp.controls.keyName(Action.INVENTORY)+": Close";
            text(g,hint,33,465,14,UiSkin.CREAM);
        } finally { g.dispose(); }
    }

    private void description(Graphics2D g,String value) {
        g.setFont(UiFonts.of(Font.PLAIN,15));
        g.setColor(UiSkin.TEXT);
        int y=385;
        String line="";
        for(String word:value.split(" ")) {
            String next=line.isEmpty()?word:line+" "+word;
            if(g.getFontMetrics().stringWidth(next)>624) {
                g.drawString(line,42,y);
                line=word;
                y+=21;
            } else line=next;
        }
        g.drawString(line,42,y);
    }

    private void text(Graphics2D g,String s,int x,int y,int size,Color color) {
        g.setFont(UiFonts.of(Font.BOLD,size));
        g.setColor(color);
        g.drawString(s,x,y);
    }

    private void slot(Graphics2D g,int x,int y,Slot slot,boolean focus,boolean special) {
        UiSkin.inset(g,x,y,60,60);
        if(special || focus) {
            g.setColor(focus?UiSkin.GOLD:new Color(0x926142));
            g.setStroke(new BasicStroke(focus?3:1));
            g.drawRect(x+1,y+1,57,57);
        }
        if(slot==null)return;
        InventoryIcons.draw(g,slot.id,x+12,y+9);
        String n=Integer.toString(slot.count);
        g.setFont(UiFonts.of(Font.BOLD,13));
        g.setColor(UiSkin.CREAM);
        g.drawString(n,x+53-g.getFontMetrics().stringWidth(n),y+53);
    }
}
