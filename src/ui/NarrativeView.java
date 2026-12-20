package ui;

import main.GamePanel;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

public final class NarrativeView {
    private final GamePanel gp;
    private String title = "", body = "";
    private int lock, remaining;
    private Runnable confirmed;
    private BufferedImage document, popupImage;
    private String documentTitle = "", documentText = "";
    private int page, pageCount = 1, readLock;
    private boolean throughRequired;
    private boolean reading;
    private static final int GIFT_TRAVEL = 36;
    public enum Gift { TORCH, PICKAXE }
    private Gift gift;
    private Point giftGiver;
    private int giftTick;
    private boolean illustrated=true;
    private Runnable readDone;
    private final Map<String, BufferedImage> images = new HashMap<>();
    public NarrativeView(GamePanel gp) { this.gp = gp; }
    public boolean modal() { return confirmed != null; }
    public boolean documentVisible() { return document != null || !documentText.isBlank(); }
    public boolean reading() { return reading; }
    public void show(String title, String body, int frames, Runnable confirmed) {
        show(title,body,"",frames,confirmed);
    }
    public void show(String title, String body, String path, int frames, Runnable confirmed) {
        popupImage=path.isBlank()?null:image(path);
        this.title = title; this.body = body; this.confirmed = confirmed;
        lock = 20; remaining = frames>0?Math.max(21,frames):0; gp.keyH.clearGameplayInput();
    }
    public void tick() {
        if (gift != null && giftTick < GIFT_TRAVEL) giftTick++;
        if (lock > 0) lock--;
        if (readLock > 0) readLock--;
        if (modal() && remaining > 0 && --remaining == 0) confirm();
    }
    public void confirm() {
        if (!modal() || lock > 0) return;
        Runnable action = confirmed; confirmed = null; action.run(); gp.keyH.clearGameplayInput();
    }
    public void document(String path) { document(path, "", ""); }
    public void document(String path, String title, String text) {
        illustrated=true;
        document = path == null || path.isBlank() ? null : image(path);
        documentTitle = title == null ? "" : title;
        documentText = text == null ? "" : text;
        page = 0; pageCount = 1;
        if (document == null && documentText.isBlank()) { reading = false; readDone = null; }
    }
    public void illustration(boolean visible) { illustrated=visible;paginate(); }
    public void read(String path, String title, String text, Runnable done) {
        document(path, title, text);
        reading = true; throughRequired = false; paginate(); readDone = done; readLock = 15; gp.keyH.clearGameplayInput();
    }
    public void readThrough(String path, String title, String text, Runnable done) {
        read(path, title, text, done);
        throughRequired = true;
    }
    public int page() { return page; }
    public int pageCount() { paginate(); return pageCount; }
    public boolean closable() { return !reading || !throughRequired; }
    public void page(int delta) {
        if (!documentVisible() || readLock > 0) return;
        paginate();
        int next = Math.max(0, Math.min(pageCount - 1, page + delta));
        if (next != page) { page = next; gp.playSoundEffect(audio.Sound.PAPER); }
    }
    public void readConfirm() { readConfirm(false); }
    public void closeDocument() {
        if (!documentVisible()) return;
        Runnable done = readDone;
        document("");
        readLock = 0;
        if (done != null) done.run();
        gp.keyH.clearGameplayInput();
    }
    public void readConfirm(boolean close) {
        if (!reading || readLock > 0) return;
        paginate();
        if ((!close || throughRequired) && page < pageCount - 1) { page(1); readLock = 8; return; }
        reading = false; readLock = 8;
        Runnable done = readDone; readDone = null;
        if (done != null) done.run();
        gp.keyH.clearGameplayInput();
    }
    private BufferedImage image(String path) {
        return images.computeIfAbsent(path, p -> {
            try (var in = getClass().getClassLoader().getResourceAsStream(p)) {
                if (in == null) throw new IllegalArgumentException("Missing document: " + p);
                return ImageIO.read(in);
            } catch (java.io.IOException e) { throw new IllegalStateException(e); }
        });
    }
    public void showGift(Gift item, Point giver) {
        gift = item;
        giftGiver = giver != null ? giver : new Point(gp.player.worldX, gp.player.worldY);
        giftTick = gp.visuals.reduceMotion() || giver == null ? GIFT_TRAVEL : 0;
    }

    public Gift gift() { return gift; }
    public boolean giftArrived() { return giftTick >= GIFT_TRAVEL; }
    public void hideGift() { gift = null; giftGiver = null; giftTick = 0; }

    private void drawGift(Graphics2D graphics) {
        var g = (Graphics2D) graphics.create();
        gp.sceneCamera.frameRoom(g);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        double t = giftTick / (double) GIFT_TRAVEL;
        double travel = t * t * (3 - 2 * t);
        int dx = giftGiver.x - gp.player.worldX;
        int dy = giftGiver.y - gp.player.worldY;
        boolean close = Math.hypot(dx, dy) <= gp.tileSize * 2;
        boolean vertical = close && Math.abs(dx) < Math.abs(dy);
        int side = dx > 0 ? -1 : 1;
        int startX = dx + side * (vertical ? 42 : gp.tileSize / 3);
        int startY = dy + (vertical ? 24 : close ? -16 : gp.tileSize);
        boolean abovePlayer = vertical && dy < 0;
        int endX = abovePlayer ? side * gp.tileSize : 0;
        int endY = abovePlayer ? -20 : -39;
        double arc = Math.sin(Math.PI * t);
        double bend = vertical && dy > 0 ? side * 32 * arc : 0;
        int x = gp.player.screenX + gp.tileSize / 2 + (int) Math.round(startX * (1 - travel) + endX * travel + bend);
        int y = gp.player.screenY + (int) Math.round(startY * (1 - travel) + endY * travel - 20 * arc);
        int size = 36 + 12 * (int) Math.round(2 * travel);
        g.translate(x, y);
        var before = g.getComposite();
        if (close) g.setComposite(AlphaComposite.SrcOver.derive((float) (.45 + .55 * travel)));
        g.setPaint(new RadialGradientPaint(0, 0, size, new float[]{0, .55f, 1},
                new Color[]{new Color(53, 26, 12, 245), new Color(102, 54, 16, 185), new Color(248, 169, 57, 0)}));
        g.fillRect(-size, -size, size * 2, size * 2);
        g.setComposite(before);
        switch (gift) {
            case TORCH -> InventoryIcons.draw(g, "TORCH", -size / 2, -size / 2, size);
            case PICKAXE -> {
                var pickaxe = image("objects/pickaxe.png");
                int scale = size / 12;
                int w = pickaxe.getWidth() * scale, h = pickaxe.getHeight() * scale;
                g.drawImage(pickaxe, -w / 2, -h / 2, w, h, null);
            }
        }
        if (giftArrived()) {
            glint(g, -28, -19, 3);
            glint(g, -10, -33, 2);
            glint(g, 27, 16, 3);
        }
        g.dispose();
    }

    private static void glint(Graphics2D g, int x, int y, int unit) {
        g.setColor(new Color(0xFFCA60));
        g.fillRect(x - 2 * unit, y, 5 * unit, unit);
        g.fillRect(x, y - 3 * unit, unit, 7 * unit);
        g.setColor(new Color(0xFFF3BD));
        g.fillRect(x - unit, y - unit, 3 * unit, 3 * unit);
    }

    public void reset() { hideGift(); throughRequired = false; confirmed = null; document = null; documentTitle = ""; documentText = ""; reading = false; readDone = null; page = 0; }
    public void draw(Graphics2D g) {
        if (gift != null) drawGift(g);
        if (documentVisible()) drawDocument(g);
        if (!modal()) return;
        g.setColor(new Color(4,9,13,210)); g.fillRect(0,0,gp.screenWidth,gp.screenHeight);
        int w=Math.min(popupImage==null?620:Math.max(620,popupImage.getWidth()+50),gp.screenWidth-60);
        int x=(gp.screenWidth-w)/2;
        g.setFont(UiFonts.of(Font.PLAIN,16));
        List<String> lines=wrap(g,body,w-50);
        int imageHeight=popupImage==null?0:popupImage.getHeight()+16;
        int h=Math.max(240,128+lines.size()*22+imageHeight), y=(gp.screenHeight-h)/2;
        UiSkin.frame(g,x,y,w,h);
        g.setFont(UiFonts.of(Font.BOLD,21)); g.setColor(UiSkin.GOLD); g.drawString(title,x+25,y+38);
        g.setFont(UiFonts.of(Font.PLAIN,16)); g.setColor(UiSkin.TEXT);
        int lineY=y+75;
        if(popupImage!=null) {
            g.drawImage(popupImage,(gp.screenWidth-popupImage.getWidth())/2,y+54,null);
            lineY+=imageHeight;
        }
        for(String line:lines) { if(line.isEmpty()){lineY+=6;continue;} g.drawString(line,x+25,lineY);lineY+=22; }
        g.setFont(UiFonts.of(Font.BOLD,12)); g.setColor(UiSkin.GOLD);
        g.drawString("ENTER  CONTINUE",x+25,y+h-25);
    }
    private int paperWidth() { return Math.min(760,gp.screenWidth-48); }
    private int paperBottom() { return reading ? gp.screenHeight-22 : gp.screenHeight-gp.ui.dialogueReserve()-12; }
    private int illustrationWidth() { return document!=null && illustrated ? paperWidth()/3 : 0; }
    private List<String> documentLines(Graphics2D g) {
        g.setFont(new Font(Font.SERIF,Font.PLAIN,18));
        return wrap(g,documentText,paperWidth()-72-illustrationWidth());
    }
    private int linesPerPage() { return Math.max(2,(paperBottom()-24-118)/25); }
    private void paginate() {
        if(documentText.isBlank()) { pageCount=1;return; }
        Graphics2D g=new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB).createGraphics();
        int count=documentLines(g).size();g.dispose();
        pageCount=Math.max(1,(count+linesPerPage()-1)/linesPerPage());
        page=Math.min(page,pageCount-1);
    }
    private void drawDocument(Graphics2D original) {
        Graphics2D g=(Graphics2D)original.create();
        try {
            g.setColor(new Color(5,10,12,185));g.fillRect(0,0,gp.screenWidth,gp.screenHeight);
            int x=(gp.screenWidth-paperWidth())/2,y=24,w=paperWidth(),h=paperBottom()-y;
            g.setColor(new Color(0,0,0,100));g.fillRoundRect(x+7,y+8,w,h,8,8);
            g.setPaint(new GradientPaint(x,y,new Color(240,224,184),x+w,y+h,new Color(210,187,139)));
            g.fillRect(x,y,w,h);
            g.setColor(new Color(115,88,51,100));g.drawRect(x+5,y+5,w-11,h-11);
            g.setColor(new Color(133,100,62,45));
            for(int row=y+12;row<y+h-8;row+=9)g.drawLine(x+9,row,x+w-10,row);
            g.setColor(new Color(75,51,33));g.setFont(new Font(Font.SERIF,Font.BOLD,22));
            g.drawString(documentTitle,x+36,y+38);
            g.setColor(new Color(117,84,46,140));g.drawLine(x+36,y+53,x+w-36,y+53);
            int imageW=illustrationWidth(),textX=x+36+imageW;
            if(document!=null && (imageW>0 || documentText.isBlank())) {
                int areaW=documentText.isBlank()?w-72:imageW-18,areaH=h-115;
                double scale=Math.min(areaW/(double)document.getWidth(),areaH/(double)document.getHeight());
                int iw=(int)(document.getWidth()*scale),ih=(int)(document.getHeight()*scale);
                g.drawImage(document,x+36+(areaW-iw)/2,y+68+(areaH-ih)/2,iw,ih,null);
            }
            if(!documentText.isBlank()) {
                List<String> lines=documentLines(g);int perPage=linesPerPage();
                pageCount=Math.max(1,(lines.size()+perPage-1)/perPage);page=Math.min(page,pageCount-1);
                g.setColor(new Color(59,43,30));int lineY=y+86;
                for(String line:lines.subList(page*perPage,Math.min(lines.size(),(page+1)*perPage))) {
                    g.drawString(line,textX,lineY);lineY+=25;
                }
            }
            g.setColor(new Color(117,84,46,140));g.drawLine(x+36,y+h-39,x+w-36,y+h-39);
            g.setFont(UiFonts.of(Font.BOLD,11));g.setColor(new Color(74,53,34));
            String hint=(pageCount>1?"PAGE "+(page+1)+" / "+pageCount+"   W/S  TURN   ":"")
                    +(reading?(page<pageCount-1?"ENTER  NEXT":"ENTER  DONE")+"   ":"")+(closable()||page>=pageCount-1?"ESC  CLOSE":"");
            g.drawString(hint,x+36,y+h-19);
        } finally {g.dispose();}
    }
    private static List<String> wrap(Graphics2D g, String text, int width) {
        List<String> out = new ArrayList<>();
        FontMetrics metrics = g.getFontMetrics();
        String[] paragraphs = text.split("\\|");
        for (int i = 0; i < paragraphs.length; i++) {
            String line = "";
            for (String word : paragraphs[i].trim().split(" ")) {
                String next = line.isEmpty() ? word : line + " " + word;
                if (metrics.stringWidth(next) > width && !line.isEmpty()) { out.add(line); line = word; } else line = next;
            }
            out.add(line);
            if (i < paragraphs.length - 1) out.add("");
        }
        return out;
    }
}
