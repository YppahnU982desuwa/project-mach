package dev.local.elytraflightfx.client;







record PanelHit(float x, float y, float width, float height, Runnable action) {

    boolean contains(float logicalX, float logicalY) {
        return logicalX >= x && logicalX < x + width && logicalY >= y && logicalY < y + height;
    }
}
