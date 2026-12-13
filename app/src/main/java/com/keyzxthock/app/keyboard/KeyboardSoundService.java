package com.keyzxthock.app.keyboard;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import com.keyzxthock.app.audio.SoundpackRuntime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
public class KeyboardSoundService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
 private final ExecutorService loader=Executors.newSingleThreadExecutor();private SharedPreferences prefs;
 @Override protected void onServiceConnected(){super.onServiceConnected();AccessibilityServiceInfo info=getServiceInfo();if(info!=null){info.flags|=AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;setServiceInfo(info);}prefs=getSharedPreferences("keyzxthock",MODE_PRIVATE);prefs.registerOnSharedPreferenceChangeListener(this);loadPack();}
 private void loadPack(){if(prefs==null)return;String dir=prefs.getString("active_soundpack_dir",null);if(dir==null){SoundpackRuntime.stop();return;}loader.execute(()->{try{SoundpackRuntime.load(getApplicationContext(),dir);Log.i("KeyzxThock","Loaded soundpack "+dir);}catch(Exception e){Log.e("KeyzxThock","Soundpack load failed",e);}});}
 @Override public void onSharedPreferenceChanged(SharedPreferences p,String key){if("active_soundpack_dir".equals(key))loadPack();}
 @Override public boolean onKeyEvent(KeyEvent event){if(event==null||event.getAction()!=KeyEvent.ACTION_DOWN||event.getRepeatCount()!=0)return false;InputDevice d=InputDevice.getDevice(event.getDeviceId());if(d==null||d.isVirtual())return false;SoundpackRuntime.playKey(event.getKeyCode());return false;}
 @Override public void onAccessibilityEvent(AccessibilityEvent event){}
 @Override public void onInterrupt(){SoundpackRuntime.stop();}
 @Override public void onDestroy(){if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(this);SoundpackRuntime.stop();loader.shutdownNow();super.onDestroy();}
}