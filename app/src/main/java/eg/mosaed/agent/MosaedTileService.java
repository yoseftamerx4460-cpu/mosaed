package eg.mosaed.agent;

import android.content.Intent;
import android.service.quicksettings.TileService;

/** The quick-settings tile: one tap opens the app ready to listen. No background work. */
public class MosaedTileService extends TileService {

    @Override public void onClick() {
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra(MainActivity.EXTRA_VOICE, true);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivityAndCollapse(i);
    }
}
