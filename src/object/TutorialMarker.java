package object;

import main.GamePanel;

import java.awt.*;

public class TutorialMarker extends SuperObject {
    private static final Color FILL = new Color(0xF2C46A);
    private static final Color LIGHT = new Color(0xFFF6D0);
    private static final Color EDGE = new Color(0x120C09);

    private boolean visible;
    private double centerX, topY;
    private int age;

    public TutorialMarker() {
        name = "Marker";
        solidArea = new Rectangle(0, 0, 0, 0);
    }

    public void point(double centerX, double topY) {
        this.centerX = centerX;
        this.topY = topY;
        worldX = (int) Math.round(centerX);
        worldY = (int) Math.round(topY);
        visible = true;
    }

    public void hide() {
        visible = false;
    }

    public boolean visible() {
        return visible;
    }

    @Override
    public void update(GamePanel gp) {
        age++;
    }

    @Override
    public void draw(Graphics g, GamePanel gp) {
        if (!visible) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g;
        int s = gp.scale;
        int bob = (int) Math.round((Math.sin(age * 0.12) + 1) * 2) * s;
        int cx = (int) Math.round(centerX) - gp.player.worldX + gp.player.screenX;
        int tip = (int) Math.round(topY) - gp.player.worldY + gp.player.screenY - 3 * s - bob;
        int half = 4 * s, height = 5 * s;
        int[] xs = {cx - half - s, cx + half + s, cx};
        int[] ys = {tip - height - s, tip - height - s, tip + s};
        g2.setColor(EDGE);
        g2.fillPolygon(xs, ys, 3);
        int[] ix = {cx - half, cx + half, cx};
        int[] iy = {tip - height, tip - height, tip};
        g2.setColor(FILL);
        g2.fillPolygon(ix, iy, 3);
        g2.setColor(LIGHT);
        g2.fillRect(cx - half + s, tip - height, 2 * s, s);
    }
}
