package dev.tiago.tankoreader.testing;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ParcelFileDescriptor;
import android.os.ProxyFileDescriptorCallback;
import android.os.SystemClock;
import android.os.storage.StorageManager;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Serves content://slowfiles/endless: a damaged 1 GB PDF read so slowly that the system engine, which
 * searches all of it, takes many minutes to give up. For the app, that is a file that hangs the engine.
 * Runs in the process of the test APK, like {@link FailingPdfChecks}.
 */
public class SlowFiles extends ContentProvider {
    private static final long SIZE = 1L << 30;
    private static final long READ_MILLIS = 200;
    private static final byte[] HEADER = "%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII);

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        HandlerThread thread = new HandlerThread("slow-file");
        thread.start();
        try {
            return getContext().getSystemService(StorageManager.class).openProxyFileDescriptor(
                ParcelFileDescriptor.MODE_READ_ONLY,
                new ProxyFileDescriptorCallback() {
                    @Override public long onGetSize() { return SIZE; }

                    @Override public int onRead(long offset, int size, byte[] data) {
                        SystemClock.sleep(READ_MILLIS);
                        int count = (int) Math.min(size, SIZE - offset);
                        Arrays.fill(data, 0, count, (byte) ' ');
                        for (long i = offset; i < HEADER.length; i++) data[(int) (i - offset)] = HEADER[(int) i];
                        return count;
                    }

                    @Override public void onRelease() { thread.quitSafely(); }
                },
                new Handler(thread.getLooper()));
        } catch (IOException e) {
            thread.quitSafely();
            throw new FileNotFoundException(e.toString());
        }
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String where, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String where, String[] args) { return 0; }
}
