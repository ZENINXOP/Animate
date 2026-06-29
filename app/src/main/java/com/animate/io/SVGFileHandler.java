package com.animate.io;

import android.annotation.SuppressLint;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import androidx.annotation.NonNull;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import com.animate.engine.DrawCanvas;
import com.animate.model.DrawingLayer;
import com.animate.utils.ColorUtils;

public class SVGFileHandler {
    private final DrawCanvas canvas;
    private final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    private String data = "";

    public SVGFileHandler(DrawCanvas canvas) {
        this.canvas = canvas;
    }

    public String getSVGString() {
        createSVG();
        return this.data;
    }

    @SuppressLint("DefaultLocale")
    public void createSVG() {
        this.data = "";
        this.data += "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n";
        this.data += String.format(
                "<svg width=\"%d\" height=\"%d\" viewport-fill=\"%s\" style=\"background-color: %<s; stroke-width: 0px;\" xmlns=\"http://www.w3.org/2000/svg\">\n",
                (int) canvas.documentSize.x,
                (int) canvas.documentSize.y,
                ColorUtils.colorToHex(canvas.documentColor)
        );

        // Serialize each layer's raw bitmap and settings independently
        for (DrawingLayer layer : canvas.getLayers()) {
            Bitmap bitmap = layer.getBitmap();
            if (bitmap == null) continue;

            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos);
            byte[] bytes = baos.toByteArray();
            String base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);

            this.data += String.format(
                    "<image id=\"%s\" name=\"%s\" opacity=\"%.2f\" visible=\"%b\" locked=\"%b\" width=\"%d\" height=\"%d\" href=\"data:image/png;base64,%s\" %s />\n",
                    layer.getId(),
                    layer.getName(),
                    layer.getOpacity(),
                    layer.isVisible(),
                    layer.isLocked(),
                    (int) canvas.documentSize.x,
                    (int) canvas.documentSize.y,
                    base64,
                    layer.isVisible() ? "" : "display=\"none\""
            );
        }
        
        this.data += "</svg>";
    }

    public void writeFile(OutputStream stream) throws IOException {
        stream.write(data.getBytes());
        stream.close();
    }

    public void loadFile(InputStream stream) {
        parseFile(
                (new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8)))
                        .lines().collect(Collectors.joining("\n"))
        );
    }

    public void parseFile(String data) {
        Document document;
        try {
            document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(data.getBytes()));
        } catch (IOException | ParserConfigurationException | SAXException e) {
            throw new RuntimeException(e);
        }

        canvas.documentSize.set(
                Float.parseFloat(document.getDocumentElement().getAttribute("width").replace("px", "")),
                Float.parseFloat(document.getDocumentElement().getAttribute("height").replace("px", ""))
        );

        if (document.getDocumentElement().hasAttribute("viewport-fill")) {
            canvas.documentColor = Color.parseColor(document.getDocumentElement().getAttribute("viewport-fill"));
        }

        // Clear existing layers
        for (DrawingLayer layer : canvas.layers) {
            layer.recycle();
        }
        canvas.layers.clear();

        NodeList images = document.getElementsByTagName("image");
        for (int i = 0; i < images.getLength(); i++) {
            Element img = (Element) images.item(i);
            String id = img.getAttribute("id");
            if (id.isEmpty()) id = java.util.UUID.randomUUID().toString();

            String name = img.getAttribute("name");
            if (name.isEmpty()) name = "Layer " + (i + 1);

            float opacity = 1.0f;
            if (img.hasAttribute("opacity")) {
                try {
                    opacity = Float.parseFloat(img.getAttribute("opacity"));
                } catch (NumberFormatException ignored) {}
            }

            boolean visible = true;
            if (img.hasAttribute("visible")) {
                visible = Boolean.parseBoolean(img.getAttribute("visible"));
            }
            if ("none".equals(img.getAttribute("display"))) {
                visible = false;
            }

            boolean locked = false;
            if (img.hasAttribute("locked")) {
                locked = Boolean.parseBoolean(img.getAttribute("locked"));
            }

            String href = img.getAttribute("href");
            Bitmap bitmap = null;
            if (href.startsWith("data:image/png;base64,")) {
                String base64 = href.substring("data:image/png;base64,".length());
                byte[] bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT);
                bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            }

            int w = (int) canvas.documentSize.x;
            int h = (int) canvas.documentSize.y;
            DrawingLayer layer = new DrawingLayer(id, name, w, h);
            layer.setOpacity(opacity);
            layer.setVisible(visible);
            layer.setLocked(locked);

            if (bitmap != null) {
                Paint p = new Paint();
                layer.getCanvas().drawBitmap(bitmap, 0, 0, p);
                bitmap.recycle();
            }
            canvas.layers.add(layer);
        }

        if (canvas.layers.isEmpty()) {
            canvas.initDefaultLayer();
        } else {
            // Set the top-most layer as active by default
            canvas.setActiveLayer(canvas.layers.get(canvas.layers.size() - 1));
        }
        canvas.invalidate();
    }
}
