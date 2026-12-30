package io.github.realhumancraft;

/** How a straight thing rests on uneven ground; nothing of Minecraft, so that it can be tested anywhere. */
final class Resting {
    /**
     * {@code at} are places along the thing from its middle, {@code height} the ground under each. Gives the
     * height of its underside at the middle and its rise per unit: it touches the ground on both sides of its
     * middle, or lies level where the middle itself is carried.
     */
    static double[] rest(double[] at, double[] height) {
        double y = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < at.length; i++) {
            if (at[i] == 0) y = Math.max(y, height[i]);
            for (int j = 0; j < at.length; j++) {
                if (at[i] < 0 && at[j] > 0) y = Math.max(y, (height[i] * at[j] - height[j] * at[i]) / (at[j] - at[i]));
            }
        }
        double low = Double.NEGATIVE_INFINITY, high = Double.POSITIVE_INFINITY;
        for (int i = 0; i < at.length; i++) {
            if (at[i] > 0) low = Math.max(low, (height[i] - y) / at[i]);
            if (at[i] < 0) high = Math.min(high, (height[i] - y) / at[i]);
        }
        return new double[] {y, Math.max(low, Math.min(high, 0))};
    }

    private Resting() {}
}
