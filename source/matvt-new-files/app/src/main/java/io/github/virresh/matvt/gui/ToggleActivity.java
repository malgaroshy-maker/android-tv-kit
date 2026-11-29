package io.github.virresh.matvt.gui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import io.github.virresh.matvt.services.MouseEventService;

/**
 * Launched when the TV firmware "opens Shahid" (Shahid remote button).
 * Toggles the mouse pointer and closes immediately, returning to the previous app.
 * If the accessibility service isn't running, opens the settings screen instead.
 */
public class ToggleActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!MouseEventService.toggleFromOutside()) {
            startActivity(new Intent(this, GuiActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
