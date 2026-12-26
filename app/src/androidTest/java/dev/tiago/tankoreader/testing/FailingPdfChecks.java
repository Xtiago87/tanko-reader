package dev.tiago.tankoreader.testing;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Process;

/**
 * Stand-ins for PdfCheckProvider, each failing in one way. They run in the process of the test APK,
 * which has none of the app's classes (not even Kotlin's), hence Java and the literal keys.
 */
public abstract class FailingPdfChecks extends ContentProvider {

    /** The Binder of Android 8 swallows an Error and answers with an empty Bundle. */
    public static class NoAnswer extends FailingPdfChecks {
        @Override public Bundle call(String method, String arg, Bundle extras) {
            throw new OutOfMemoryError("Test");
        }
    }

    public static class UnknownAnswer extends FailingPdfChecks {
        @Override public Bundle call(String method, String arg, Bundle extras) {
            return answer(99);
        }
    }

    public static class Dies extends FailingPdfChecks {
        @Override public Bundle call(String method, String arg, Bundle extras) {
            Process.killProcess(Process.myPid());
            return null;
        }
    }

    /** Reaches the app as a SecurityException, the same type of a password-protected PDF. */
    public static class Refuses extends FailingPdfChecks {
        @Override public Bundle call(String method, String arg, Bundle extras) {
            throw new SecurityException("Test");
        }
    }

    public static class OutOfMemory extends FailingPdfChecks {
        @Override public Bundle call(String method, String arg, Bundle extras) {
            return answer(3);
        }
    }

    static Bundle answer(int result) {
        Bundle answer = new Bundle();
        answer.putInt("result", result);
        answer.putInt("pid", Process.myPid());
        return answer;
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String where, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String where, String[] args) { return 0; }
}
