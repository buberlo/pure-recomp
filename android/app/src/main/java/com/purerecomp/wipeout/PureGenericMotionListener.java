package com.purerecomp.wipeout;

import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

import org.libsdl.app.SDLControllerManager;

class PureGenericMotionListener implements View.OnGenericMotionListener {
    private final View.OnGenericMotionListener delegate;

    PureGenericMotionListener(View.OnGenericMotionListener delegate) {
        this.delegate = delegate;
    }

    @Override
    public boolean onGenericMotion(View v, MotionEvent event) {
        int src = event.getSource();
        if ((src & InputDevice.SOURCE_CLASS_JOYSTICK) != 0
                || (src & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {
            return SDLControllerManager.handleJoystickMotionEvent(event);
        }
        return delegate != null && delegate.onGenericMotion(v, event);
    }
}