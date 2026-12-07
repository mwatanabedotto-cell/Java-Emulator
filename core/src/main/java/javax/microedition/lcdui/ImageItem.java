package javax.microedition.lcdui;

public class ImageItem extends Item {
    private Image image;
    private String altText;
    private int appearance;

    public ImageItem(String label, Image img, int layout, String altText) {
        this(label, img, layout, altText, PLAIN);
    }

    public ImageItem(String label, Image image, int layout, String altText, int appearanceMode) {
        super(label);
        this.image = image;
        this.layout = layout;
        this.altText = altText;
        this.appearance = appearanceMode;
    }

    public Image getImage() {
        return image;
    }

    public void setImage(Image img) {
        image = img;
        repaintOwner();
    }

    public String getAltText() {
        return altText;
    }

    public void setAltText(String text) {
        altText = text;
    }

    public int getAppearanceMode() {
        return appearance;
    }

    @Override
    int contentHeight(int w) {
        return image != null ? image.getHeight() : 0;
    }

    @Override
    void paintContent(Graphics g, int x, int y, int w, boolean focused) {
        if (image == null) return;
        g.drawImage(image, alignX(layout, x, w, image.getWidth()), y, Graphics.TOP | Graphics.LEFT);
    }
}
