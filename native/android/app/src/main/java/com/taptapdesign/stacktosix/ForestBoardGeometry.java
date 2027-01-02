package com.taptapdesign.stacktosix;

/** Top-left projection of NativeBoardGeometry and NativeGameplayChromePlan. All lengths are dp. */
record ForestBoardGeometry(float left, float top, float scale, float width,
                           boolean tablet, float valueRow, float meterTop, float meterHeight) {
    static final int DIE = 128;
    static final int STRIDE = 148;
    private static final float TABLET_HUD_SCALE = 1.4f;

    static ForestBoardGeometry make(float width, float height, float safeTop, float safeBottom,
                                    int columns, int rows, boolean forestScenery) {
        boolean tablet = width >= 600 && height >= 850 && height > width;
        float boardWidth = columns * STRIDE - (STRIDE - DIE);
        float boardHeight = rows * STRIDE - (STRIDE - DIE);
        if (tablet && columns == 7 && (rows == 8 || rows == 9)) {
            return tabletBoard(width, height, safeTop, safeBottom, boardWidth, boardHeight, rows);
        }
        boolean mediumWidth = width >= 768 && width <= 1400;
        boolean mobile = width < 768 || height > width;
        float hudTop = mobile ? Math.max(44, safeTop) + 48 : 20 + Math.round(height * .004f) + safeTop;
        if (mediumWidth) hudTop -= 56;
        if (mobile && !mediumWidth) hudTop -= Math.round(height * .047f);
        hudTop -= 8;
        float valueRow = hudTop + 20;
        float meterTop = valueRow + 24 + Math.round(height * .02f) - 8;
        float boardMeterBottom = tablet ? safeTop + 63 * (width / 390) : meterTop + 10;
        float laneTop = boardMeterBottom + 24;
        float footer = 24 + safeBottom;
        if (forestScenery && mobile && !tablet) {
            footer = Math.max(footer, Math.min(width * .18f, height * .11f));
        }
        float available = Math.max(1, height - laneTop - footer);
        float padding = mediumWidth ? 40 : 24;
        float scale = Math.max(.001f, Math.min(Math.max(1, width - 2 * padding) / boardWidth,
                available / boardHeight));
        float renderedWidth = boardWidth * scale;
        float left = Math.min(Math.max(Math.round((width - renderedWidth) / 2), padding),
                width - padding - renderedWidth);
        float top = Math.round(laneTop + (available - boardHeight * scale) / 2 - 12) + (tablet ? 8 : 7.5f);
        if (tablet) {
            valueRow = tabletValueRow(width, safeTop);
            meterTop = valueRow + 33 * TABLET_HUD_SCALE + 8;
        }
        return new ForestBoardGeometry(left + (tablet ? 0 : 1.4f), top, scale, renderedWidth,
                tablet, valueRow, meterTop, tablet ? 10 * TABLET_HUD_SCALE : 10);
    }

    /** Center inside the painted phone HUD/footer lane without enlarging dice. */
    ForestBoardGeometry fittingArcadePhoneLane(float dividerBottom, float footerTop,
                                               int columns, int rows) {
        float laneTop = dividerBottom + 12;
        float laneBottom = footerTop - 12;
        if (laneBottom <= laneTop) return this;
        float boardWidth = columns * STRIDE - (STRIDE - DIE);
        float boardHeight = rows * STRIDE - (STRIDE - DIE);
        float fittedScale = Math.min(scale, (laneBottom - laneTop) / boardHeight);
        float fittedWidth = boardWidth * fittedScale;
        float centerX = left + width / 2;
        return new ForestBoardGeometry(centerX - fittedWidth / 2,
                (laneTop + laneBottom - boardHeight * fittedScale) / 2,
                fittedScale, fittedWidth, tablet, valueRow, meterTop, meterHeight);
    }

    private static ForestBoardGeometry tabletBoard(float width, float height, float safeTop, float safeBottom,
                                                  float boardWidth, float boardHeight, int rows) {
        float base = width / 390;
        float valueRow = tabletValueRow(width, safeTop);
        float meterTop = valueRow + 33 * TABLET_HUD_SCALE + 8;
        float rawMeterBottom = safeTop + 63 * base;
        float bottom = height - Math.max(safeBottom, width * .20f);
        float laneHeight = Math.max(1, bottom - rawMeterBottom);
        float laneWidth = Math.max(1, width - (width >= 768 ? 80 : 48));
        float baseline = Math.max(.001f, Math.min(Math.min(laneWidth / boardWidth, laneHeight / boardHeight),
                Math.max(1, height - rawMeterBottom - 48 - safeBottom) / (9 * STRIDE - (STRIDE - DIE))));
        float scale = baseline;
        float top = height - ((height - bottom) + laneHeight / 2 + boardHeight * baseline / 2 - 40);
        if (width > 820) {
            float widthScale = width / 820;
            ForestBoardGeometry reference = make(820, 1180, safeTop, safeBottom, 7, rows, false);
            float gridTop = Math.max(rawMeterBottom, meterTop + 10 * TABLET_HUD_SCALE)
                    + 24 + 32 * (widthScale - 1);
            float footer = Math.max(safeBottom + 24, height * .085f);
            float fitted = Math.max(.001f, (height - gridTop - footer) / boardHeight);
            scale = Math.max(baseline, Math.min(Math.min(reference.scale * widthScale, fitted),
                    laneWidth / boardWidth));
            if (scale > baseline) {
                float centered = (height - bottom) + laneHeight / 2 - boardHeight * scale / 2 - 40;
                float bottomLeft = Math.min(height - gridTop - boardHeight * scale,
                        Math.max(footer, centered));
                top = height - bottomLeft - boardHeight * scale;
            }
        }
        return new ForestBoardGeometry((width - boardWidth * scale) / 2, top, scale, boardWidth * scale,
                true, valueRow, meterTop, 10 * TABLET_HUD_SCALE);
    }

    private static float tabletValueRow(float width, float safeTop) {
        return safeTop + 30.5f * width / 390 - 10.5f * TABLET_HUD_SCALE + 12;
    }
}
