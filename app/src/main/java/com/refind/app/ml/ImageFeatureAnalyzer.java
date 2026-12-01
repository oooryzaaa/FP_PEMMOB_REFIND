package com.refind.app.ml;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabel;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ImageFeatureAnalyzer {

    public interface Callback {
        void onResult(List<String> labels, String dominantColorHex);
    }

    private final ImageLabeler labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS);

    public void analyze(Bitmap bitmap, Callback callback) {
        if (bitmap == null) {
            callback.onResult(new ArrayList<>(), "#808080");
            return;
        }
        InputImage image = InputImage.fromBitmap(bitmap, 0);
        labeler.process(image)
                .addOnSuccessListener(labels -> {
                    List<String> result = new ArrayList<>();
                    for (ImageLabel label : labels) {
                        if (label.getConfidence() >= 0.5f) {
                            result.add(label.getText().toLowerCase(Locale.ROOT));
                        }
                    }
                    if (result.size() > 5) {
                        result = new ArrayList<>(result.subList(0, 5));
                    }
                    callback.onResult(result, dominantColor(bitmap));
                })
                .addOnFailureListener(e -> callback.onResult(new ArrayList<>(), dominantColor(bitmap)));
    }

    public static String dominantColor(Bitmap source) {
        Bitmap bitmap = Bitmap.createScaledBitmap(source, 64, 64, false);
        int[] pixels = new int[64 * 64];
        bitmap.getPixels(pixels, 0, 64, 0, 0, 64, 64);

        Map<Integer, int[]> buckets = new HashMap<>();
        for (int pixel : pixels) {
            if (Color.alpha(pixel) < 128) {
                continue;
            }
            int red = Color.red(pixel);
            int green = Color.green(pixel);
            int blue = Color.blue(pixel);
            int key = (red / 32) * 1024 + (green / 32) * 32 + (blue / 32);
            int[] accumulator = buckets.get(key);
            if (accumulator == null) {
                accumulator = new int[4];
                buckets.put(key, accumulator);
            }
            accumulator[0]++;
            accumulator[1] += red;
            accumulator[2] += green;
            accumulator[3] += blue;
        }

        int[] best = null;
        int bestCount = -1;
        for (int[] accumulator : buckets.values()) {
            if (accumulator[0] > bestCount) {
                bestCount = accumulator[0];
                best = accumulator;
            }
        }
        if (best == null || best[0] == 0) {
            return "#808080";
        }
        int red = best[1] / best[0];
        int green = best[2] / best[0];
        int blue = best[3] / best[0];
        return String.format(Locale.US, "#%02X%02X%02X", red, green, blue);
    }

    public void close() {
        labeler.close();
    }
}
