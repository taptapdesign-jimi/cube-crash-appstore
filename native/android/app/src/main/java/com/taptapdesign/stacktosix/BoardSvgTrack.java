package com.taptapdesign.stacktosix;

import org.xmlpull.v1.XmlPullParser;

/** Finite interpolation of authored SVG transform and opacity keyframes. */
record BoardSvgTrack(double duration, float[] times, float[][] values, float[][] splines) {
    float sample(double time, int dimension) {
        if (time >= duration) {
            float[] last = values[values.length - 1];
            return last[Math.min(last.length - 1, dimension)];
        }
        double progress = time / duration;
        int index = 0;
        // A duplicate time marks an instantaneous authored state change.
        while (index + 2 < times.length && progress >= times[index + 1]) index++;
        double span = times[index + 1] - times[index];
        double p = span > 0 ? Math.min(1, Math.max(0, (progress - times[index]) / span)) : 1;
        if (splines != null) {
            float[] spline = splines[index];
            double low = 0, high = 1;
            for (int step = 0; step < 24; step++) {
                double t = (high + low) / 2;
                if (bezier(t, spline[0], spline[2]) < p) low = t;
                else high = t;
            }
            p = bezier((high + low) / 2, spline[1], spline[3]);
        }
        int column = Math.min(values[index].length - 1, dimension);
        return (float) (values[index][column] + (values[index + 1][column] - values[index][column]) * p);
    }

    private static double bezier(double t, double a, double b) {
        double q = 1 - t;
        return 3 * q * q * t * a + 3 * q * t * t * b + t * t * t;
    }

    static BoardSvgTrack read(XmlPullParser xml, double duration) {
        String[] keys = required(xml, "values").split(";");
        float[] times = numbers(required(xml, "keyTimes"));
        float[][] values = new float[keys.length][];
        boolean scalarScale = "scale".equals(xml.getAttributeValue(null, "type"));
        for (int i = 0; i < keys.length; i++) {
            float[] key = numbers(keys[i]);
            values[i] = scalarScale && key.length == 1 ? new float[]{key[0], key[0]} : key;
        }
        if (times.length < 2 || times.length != values.length) throw new IllegalArgumentException("Invalid SVG track");
        for (int i = 0; i + 1 < times.length; i++) {
            if (times[i + 1] < times[i] || values[i].length != values[i + 1].length) {
                throw new IllegalArgumentException("Invalid SVG keyframe");
            }
        }
        float[][] splines = null;
        if ("spline".equals(xml.getAttributeValue(null, "calcMode"))) {
            String[] curves = required(xml, "keySplines").split(";");
            if (curves.length + 1 != times.length) throw new IllegalArgumentException("Invalid SVG spline list");
            splines = new float[curves.length][];
            for (int i = 0; i < curves.length; i++) {
                splines[i] = numbers(curves[i]);
                if (splines[i].length != 4) throw new IllegalArgumentException("Invalid SVG spline");
            }
        }
        return new BoardSvgTrack(duration, times, values, splines);
    }

    private static String required(XmlPullParser xml, String name) {
        String value = xml.getAttributeValue(null, name);
        if (value == null || value.isEmpty()) throw new IllegalArgumentException("Missing SVG " + name);
        return value;
    }

    private static float[] numbers(String raw) {
        String[] parts = raw.trim().split("[; ,]+");
        float[] result = new float[parts.length];
        for (int i = 0; i < parts.length; i++) result[i] = Float.parseFloat(parts[i]);
        return result;
    }
}
