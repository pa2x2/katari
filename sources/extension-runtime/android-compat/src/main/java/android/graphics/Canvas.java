package android.graphics;

import android.annotation.ColorInt;
import android.annotation.ColorLong;
import android.annotation.NonNull;
import android.annotation.Nullable;
import app.katari.extension.compat.graphics.PaintText;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public final class Canvas {
    private final BufferedImage canvasImage;
    private final Graphics2D canvas;
    private final List<State> saved = new ArrayList<>();

    // What save() keeps: the clip is in the coordinates of its own transform
    private static final class State {
        final AffineTransform transform;
        final Shape clip;

        State(AffineTransform transform, Shape clip) {
            this.transform = transform;
            this.clip = clip;
        }
    }

    public Canvas(Bitmap bitmap) {
        canvasImage = bitmap.getImage();
        canvas = canvasImage.createGraphics();
        canvas.clipRect(0, 0, canvasImage.getWidth(), canvasImage.getHeight());
        // Java otherwise moves lines to whole pixels
        canvas.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    public int getWidth() {
        return canvasImage.getWidth();
    }

    public int getHeight() {
        return canvasImage.getHeight();
    }

    public void drawBitmap(@NonNull Bitmap bitmap, @Nullable Rect src, @NonNull Rect dst, @Nullable Paint paint) {
        drawBitmap(bitmap, src, new RectF(dst), paint);
    }

    public void drawBitmap(@NonNull Bitmap bitmap, @Nullable Rect src, @NonNull RectF dst, @Nullable Paint paint) {
        Rect whole = new Rect(0, 0, bitmap.getWidth(), bitmap.getHeight());
        Rect from = src == null ? whole : src;
        if (from.isEmpty() || dst.isEmpty()) return;
        AffineTransform placed = AffineTransform.getTranslateInstance(dst.left, dst.top);
        placed.scale(dst.width() / (double) from.width(), dst.height() / (double) from.height());
        // Only the part of src the bitmap has is drawn, where it would be had the bitmap all of it
        Rect part = new Rect(from);
        if (!part.intersect(whole)) return;
        placed.translate(part.left - from.left, part.top - from.top);
        drawImage(bitmap.getImage().getSubimage(part.left, part.top, part.width(), part.height()), placed, paint);
    }

    public void drawBitmap(@NonNull Bitmap bitmap, float left, float top, @Nullable Paint paint) {
        drawImage(bitmap.getImage(), AffineTransform.getTranslateInstance(left, top), paint);
    }

    public void drawBitmap(@NonNull Bitmap bitmap, @NonNull Matrix matrix, @Nullable Paint paint) {
        drawImage(bitmap.getImage(), matrix.getTransform(), paint);
    }

    private void drawImage(BufferedImage image, AffineTransform placed, @Nullable Paint paint) {
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, paint != null && paint.isFilterBitmap()
                ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        Composite composite = canvas.getComposite();
        if (paint != null) {
            canvas.setComposite(AlphaComposite.SrcOver.derive(paint.getAlpha() / 255f));
        }
        canvas.drawImage(filtered(image, paint), placed, null);
        canvas.setComposite(composite);
    }

    // The paint's colour matrix, the only colour filter applied here
    @Nullable
    private static ColorMatrixColorFilter colorMatrix(@Nullable Paint paint) {
        return paint != null && paint.getColorFilter() instanceof ColorMatrixColorFilter
                ? (ColorMatrixColorFilter) paint.getColorFilter() : null;
    }

    private static BufferedImage filtered(BufferedImage image, @Nullable Paint paint) {
        ColorMatrixColorFilter filter = colorMatrix(paint);
        if (filter == null) {
            return image;
        }
        int width = image.getWidth();
        int height = image.getHeight();
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = filter.filter(pixels[i]);
        }
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, width, height, pixels, 0, width);
        return result;
    }

    public void drawText(@NonNull char[] text, int index, int count, float x, float y,
            @NonNull Paint paint) {
        drawText(new String(text, index, count), x, y, paint);
    }

    public void drawText(@NonNull String text, float x, float y, @NonNull Paint paint) {
        if (text.isEmpty() || paint.getTextSize() == 0) return;
        TextLayout layout = PaintText.layout(text, paint);
        switch (paint.getTextAlign()) {
            case CENTER:
                x -= layout.getAdvance() / 2;
                break;
            case RIGHT:
                x -= layout.getAdvance();
                break;
            default:
                break;
        }
        if (paint.getStyle() == Paint.Style.FILL) {
            applyPaint(paint);
            layout.draw(canvas, x, y);
        } else {
            drawShape(layout.getOutline(AffineTransform.getTranslateInstance(x, y)), paint);
        }
    }

    public void drawText(@NonNull String text, int start, int end, float x, float y,
            @NonNull Paint paint) {
        drawText(text.substring(start, end), x, y, paint);
    }

    public void drawText(@NonNull CharSequence text, int start, int end, float x, float y,
            @NonNull Paint paint) {
        String str = text.subSequence(start, end).toString();
        drawText(str, x, y, paint);
    }

    public void drawRect(float left, float top, float right, float bottom, @NonNull Paint paint) {
        drawShape(rectangle(left, top, right, bottom), paint);
    }

    public void drawRect(@NonNull Rect rect, @NonNull Paint paint) {
        drawRect(rect.left, rect.top, rect.right, rect.bottom, paint);
    }

    public void drawRect(@NonNull RectF rect, @NonNull Paint paint) {
        drawRect(rect.left, rect.top, rect.right, rect.bottom, paint);
    }

    public void drawRoundRect(@NonNull RectF rect, float rx, float ry, @NonNull Paint paint) {
        drawRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, paint);
    }

    public void drawRoundRect(float left, float top, float right, float bottom, float rx, float ry,
            @NonNull Paint paint) {
        // Java's corners are as wide and high as the whole ellipse
        drawShape(new RoundRectangle2D.Float(left, top, right - left, bottom - top, rx * 2, ry * 2), paint);
    }

    public void drawCircle(float cx, float cy, float radius, @NonNull Paint paint) {
        drawShape(new Ellipse2D.Float(cx - radius, cy - radius, radius * 2, radius * 2), paint);
    }

    public void drawLine(float startX, float startY, float stopX, float stopY, @NonNull Paint paint) {
        applyPaint(paint);
        canvas.draw(new Line2D.Float(startX, startY, stopX, stopY));
    }

    public void drawPath(@NonNull Path path, @NonNull Paint paint) {
        drawShape(path.getShape(), paint);
    }

    public void drawPoint(float x, float y, Paint paint) {
        applyPaint(paint);
        float size = strokeWidth(paint);
        float left = x - size / 2;
        float top = y - size / 2;
        canvas.fill(paint.getStrokeCap() == Paint.Cap.ROUND
                ? new Ellipse2D.Float(left, top, size, size)
                : new Rectangle2D.Float(left, top, size, size));
    }

    public void translate(float dx, float dy) {
        canvas.translate(dx, dy);
    }

    public void scale(float sx, float sy) {
        canvas.scale(sx, sy);
    }

    public final void scale(float sx, float sy, float px, float py) {
        translate(px, py);
        scale(sx, sy);
        translate(-px, -py);
    }

    public void rotate(float degrees) {
        canvas.rotate(Math.toRadians(degrees));
    }

    public final void rotate(float degrees, float px, float py) {
        canvas.rotate(Math.toRadians(degrees), px, py);
    }

    public int getSaveCount() {
        return saved.size() + 1;
    }

    public int save() {
        int saveCount = getSaveCount();
        saved.add(new State(canvas.getTransform(), canvas.getClip()));
        return saveCount;
    }

    public void restoreToCount(int saveCount) {
        if (saveCount < 1) {
            throw new IllegalArgumentException(
                    "Underflow in restoreToCount - more restores than saves");
        }
        while (getSaveCount() > saveCount) {
            restore();
        }
    }

    public void restore() {
        if (saved.isEmpty()) {
            throw new IllegalStateException("Underflow in restore - more restores than saves");
        }
        State state = saved.remove(saved.size() - 1);
        canvas.setTransform(state.transform);
        canvas.setClip(state.clip);
    }

    public boolean clipRect(float left, float top, float right, float bottom) {
        canvas.clip(rectangle(left, top, right, bottom));
        return !canvas.getClipBounds().isEmpty();
    }

    public boolean getClipBounds(@NonNull Rect bounds) {
        Rectangle r = canvas.getClipBounds();
        bounds.set(r.x, r.y, r.x + r.width, r.y + r.height);
        return !r.isEmpty();
    }

    public void drawColor(@ColorInt int colorInt) {
        drawColor(Color.pack(colorInt));
    }

    public void drawColor(@ColorLong long colorLong) {
        AffineTransform transform = canvas.getTransform();
        canvas.setTransform(new AffineTransform());
        canvas.setColor(Color.valueOf(colorLong).toJavaColor());
        canvas.fillRect(0, 0, getWidth(), getHeight());
        canvas.setTransform(transform);
    }

    private static Rectangle2D rectangle(float left, float top, float right, float bottom) {
        return new Rectangle2D.Float(left, top, right - left, bottom - top);
    }

    private void drawShape(Shape shape, Paint paint) {
        applyPaint(paint);
        if (paint.getStyle() != Paint.Style.STROKE) {
            canvas.fill(shape);
        }
        if (paint.getStyle() != Paint.Style.FILL) {
            canvas.draw(shape);
        }
    }

    private void applyPaint(Paint paint) {
        ColorMatrixColorFilter filter = colorMatrix(paint);
        canvas.setColor(filter == null
                ? Color.valueOf(paint.getColorLong()).toJavaColor()
                : new java.awt.Color(filter.filter(paint.getColor()), true));
        canvas.setStroke(new BasicStroke(
                strokeWidth(paint), strokeCap(paint), strokeJoin(paint), Math.max(paint.getStrokeMiter(), 1)));
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, paint.isAntiAlias()
                ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
    }

    // A width of 0 is a line one pixel wide however the canvas is scaled, which Java draws almost invisible
    private float strokeWidth(Paint paint) {
        float width = paint.getStrokeWidth();
        if (width > 0) return width;
        double scale = Math.sqrt(Math.abs(canvas.getTransform().getDeterminant()));
        return scale == 0 ? 1 : (float) (1 / scale);
    }

    private static int strokeCap(Paint paint) {
        switch (paint.getStrokeCap()) {
            case SQUARE:
                return BasicStroke.CAP_SQUARE;
            case ROUND:
                return BasicStroke.CAP_ROUND;
            default:
                return BasicStroke.CAP_BUTT;
        }
    }

    private static int strokeJoin(Paint paint) {
        switch (paint.getStrokeJoin()) {
            case ROUND:
                return BasicStroke.JOIN_ROUND;
            case BEVEL:
                return BasicStroke.JOIN_BEVEL;
            default:
                return BasicStroke.JOIN_MITER;
        }
    }
}
