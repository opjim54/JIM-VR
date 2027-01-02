package com.jimvr.xr;

import android.view.Surface;

interface IShellService {
    void destroy() = 16777114;

    int createDisplay(String name, int width, int height, int dpi, in Surface surface) = 1;
    void resizeDisplay(int displayId, int width, int height, int dpi) = 2;
    void setSurface(int displayId, in Surface surface) = 3;
    void releaseDisplay(int displayId) = 4;

    String launch(int displayId, String component) = 5;
    int hasContent(int displayId) = 6;

    oneway void touch(int displayId, int action, float x, float y, long downTime) = 7;
    oneway void scroll(int displayId, float x, float y, float h, float v) = 8;
    oneway void key(int displayId, int action, int keyCode, int metaState) = 9;

    oneway void watchIme(boolean on) = 10;
    int takeImeShownDisplay() = 11;
}
