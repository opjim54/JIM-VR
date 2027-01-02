package com.jimvr.xr.apps;

import android.view.Surface;

interface IJvShellService {
    void destroy();
    int createVirtualDisplay(String name, int width, int height, int dpi, in Surface surface);
    void releaseVirtualDisplay(int displayId);
    boolean launchPackageOnDisplay(String packageName, int displayId);
    void injectTap(int displayId, float x, float y);
    void injectKeyEvent(int displayId, int keyCode);
}
