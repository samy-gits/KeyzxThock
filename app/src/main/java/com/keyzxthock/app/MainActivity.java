package com.keyzxthock.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int PICK_AUDIO = 41;
    private TextView soundpackStatus;

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView label(String value, int size, int color) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        return v;
    }

    private Button action(String title, Runnable run) {
        Button b = new Button(this);
        b.setText(title);
        b.setAllCaps(false);
        b.setOnClickListener(v -> run.run());
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(15, 17, 20));
        getWindow().setNavigationBarColor(Color.rgb(15, 17, 20));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(28), dp(24), dp(24));
        page.setBackgroundColor(Color.rgb(15, 17, 20));

        TextView brand = label("K E Y Z X T H O C K", 12, Color.rgb(174, 183, 194));
        page.addView(brand);

        TextView hero = label("Make every keystroke\nfeel mechanical.", 30, Color.WHITE);
        hero.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(-1, -2);
        heroLp.topMargin = dp(34);
        page.addView(hero, heroLp);

        TextView sub = label("A sound engine for your physical keyboard.", 15, Color.rgb(155, 164, 176));
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.topMargin = dp(12);
        page.addView(sub, subLp);

        TextView heading = label("ACTIVE SOUND PROFILE", 12, Color.rgb(174, 183, 194));
        LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(-1, -2);
        headLp.topMargin = dp(42);
        page.addView(heading, headLp);

        soundpackStatus = label("No soundpack imported", 18, Color.WHITE);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.topMargin = dp(10);
        page.addView(soundpackStatus, statusLp);

        Button importButton = action("Import audio file", this::pickAudio);
        LinearLayout.LayoutParams importLp = new LinearLayout.LayoutParams(-1, -2);
        importLp.topMargin = dp(22);
        page.addView(importButton, importLp);

        Button accessButton = action("Open accessibility settings",
            () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        LinearLayout.LayoutParams accessLp = new LinearLayout.LayoutParams(-1, -2);
        accessLp.topMargin = dp(10);
        page.addView(accessButton, accessLp);

        TextView foot = label("EARLY PROTOTYPE  ·  Soundpack parsing and playback are next. Key events are passed through to the app you're typing in.", 12, Color.rgb(128, 138, 151));
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(-1, -2);
        footLp.topMargin = dp(30);
        page.addView(foot, footLp);

        setContentView(page);
    }

    private void pickAudio() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("audio/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, PICK_AUDIO);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_AUDIO && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) soundpackStatus.setText("Selected: " + uri.getLastPathSegment());
        }
    }
}
