package com.keyzxthock.app.keyboard;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

public class KeyboardSoundService extends AccessibilityService {
    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(info);
        }
    }

    @Override public boolean onKeyEvent(KeyEvent event) {
        if (event == null || event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0)
            return false;
        InputDevice device = InputDevice.getDevice(event.getDeviceId());
        if (device == null || device.isVirtual()) return false;

        // TODO: resolve keycode through the imported soundpack and trigger the audio engine.
        // Returning false preserves normal typing in the focused application.
        return false;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Deliberately do not inspect window content or typed text.
    }

    @Override public void onInterrupt() { }
}
