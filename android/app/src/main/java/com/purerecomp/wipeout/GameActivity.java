package com.purerecomp.wipeout;

import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.database.Cursor;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.util.Log;
import android.view.DisplayCutout;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import org.libsdl.app.SDLActivity;
import org.libsdl.app.SDLControllerManager;

import java.util.ArrayList;

public class GameActivity extends SDLActivity {
    private static final int kPickTree = 0x50555201;
    private static final Object sPickLock = new Object();
    private static boolean sPickDone;
    private static String sPickResult;
    private static int sPureInputLogCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        installInputHooks();
    }

    @Override
    protected void onResume() {
        super.onResume();
        installInputHooks();
    }

    private void installInputHooks() {
        if (mSurface == null) return;
        mSurface.setOnGenericMotionListener(new PureGenericMotionListener(SDLActivity.getMotionListener()));
        mSurface.requestFocus();
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (sPureInputLogCount < 10) {
            Log.i("PureInput",
                "motion action=" + event.getActionMasked() + " device=" + event.getDeviceId() + " source=0x"
                    + Integer.toHexString(event.getSource()));
            sPureInputLogCount++;
        }
        int src = event.getSource();
        if ((src & InputDevice.SOURCE_CLASS_JOYSTICK) != 0
                || (src & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) {
            if (SDLControllerManager.handleJoystickMotionEvent(event)) return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (sPureInputLogCount < 10) {
            Log.i("PureInput",
                "key action=" + event.getAction() + " code=" + event.getKeyCode() + " device=" + event.getDeviceId()
                    + " source=0x" + Integer.toHexString(event.getSource()));
            sPureInputLogCount++;
        }
        if (mSurface != null && SDLControllerManager.isDeviceSDLJoystick(event.getDeviceId())) {
            int action = event.getAction();
            if (action == KeyEvent.ACTION_DOWN || action == KeyEvent.ACTION_UP) {
                if (SDLActivity.handleKeyEvent(mSurface, event.getKeyCode(), event, null)) return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void setOrientationBis(int w, int h, boolean resizable, String hint) {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
    }

    public static int[] cutoutInsets() {
        int[] result = new int[4];
        if (mSingleton == null) return result;
        View view = mSingleton.getWindow().getDecorView();
        WindowInsets insets = view.getRootWindowInsets();
        if (insets == null) return result;
        if (Build.VERSION.SDK_INT >= 30) {
            Insets cutout = insets.getInsets(WindowInsets.Type.displayCutout());
            result[0] = cutout.left;
            result[1] = cutout.top;
            result[2] = cutout.right;
            result[3] = cutout.bottom;
        } else {
            DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout == null) return result;
            result[0] = cutout.getSafeInsetLeft();
            result[1] = cutout.getSafeInsetTop();
            result[2] = cutout.getSafeInsetRight();
            result[3] = cutout.getSafeInsetBottom();
        }
        return result;
    }

    public static String pickFolder() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        return pick(intent);
    }

    public static String pickDocument() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return pick(intent);
    }

    private static String pick(Intent intent) {
        if (mSingleton == null) return null;
        synchronized (sPickLock) {
            sPickDone = false;
            sPickResult = null;
        }
        mSingleton.runOnUiThread(() -> {
            try {
                mSingleton.startActivityForResult(intent, kPickTree);
            } catch (Exception e) {
                finishPick(null);
            }
        });
        synchronized (sPickLock) {
            while (!sPickDone) {
                try {
                    sPickLock.wait();
                } catch (InterruptedException e) {
                    return null;
                }
            }
            return sPickResult;
        }
    }

    private static void finishPick(String result) {
        synchronized (sPickLock) {
            sPickResult = result;
            sPickDone = true;
            sPickLock.notifyAll();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == kPickTree) {
            Uri uri = resultCode == RESULT_OK && data != null ? data.getData() : null;
            finishPick(uri != null ? uri.toString() : null);
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    public static void relaunch() {
        if (mSingleton == null) return;
        Intent launch = mSingleton.getPackageManager().getLaunchIntentForPackage(mSingleton.getPackageName());
        if (launch == null || launch.getComponent() == null) return;
        mSingleton.startActivity(Intent.makeRestartActivityTask(launch.getComponent()));
        Runtime.getRuntime().exit(0);
    }

    public static String treeRoot(String treeUri) {
        Uri tree = Uri.parse(treeUri);
        return DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            .toString();
    }

    public static String[] listFolder(String folderUri) {
        ArrayList<String> entries = new ArrayList<>();
        Uri folder = Uri.parse(folderUri);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(folder,
            DocumentsContract.getDocumentId(folder));
        ContentResolver resolver = mSingleton.getContentResolver();
        String[] columns = {DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                            DocumentsContract.Document.COLUMN_MIME_TYPE};
        try (Cursor cursor = resolver.query(children, columns, null, null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                String id = cursor.getString(0);
                String name = cursor.getString(1);
                boolean directory = DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2));
                Uri child = DocumentsContract.buildDocumentUriUsingTree(folder, id);
                entries.add((directory ? "d/" : "f/") + name + "/" + child);
            }
        } catch (Exception e) {
            return null;
        }
        return entries.toArray(new String[0]);
    }

    public static String create(String folderUri, String name, boolean directory) {
        try {
            Uri created = DocumentsContract.createDocument(mSingleton.getContentResolver(), Uri.parse(folderUri),
                directory ? DocumentsContract.Document.MIME_TYPE_DIR : "application/octet-stream", name);
            return created != null ? created.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static int openDocument(String uri, String mode) {
        try {
            ParcelFileDescriptor descriptor =
                mSingleton.getContentResolver().openFileDescriptor(Uri.parse(uri), mode.equals("w") ? "wt" : mode);
            return descriptor != null ? descriptor.detachFd() : -1;
        } catch (Exception e) {
            return -1;
        }
    }
}