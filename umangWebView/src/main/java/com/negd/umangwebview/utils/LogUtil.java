package com.negd.umangwebview.utils;

import android.util.Log;

import com.negd.umangwebview.BuildConfig;

/**
 * The only logging entry point for the SDK. Nothing is written to logcat in a
 * release build of the library, so tokens, URLs, device data or file contents
 * can never reach the device log from SDK code.
 */
public class LogUtil {

    private LogUtil() {
        // private constructor
    }

    private static final boolean PRINT_LOG = BuildConfig.DEBUG;

    public static boolean isEnabled() {
        return PRINT_LOG;
    }

    public static void d(String tag, String msg) {
        if (PRINT_LOG)
            Log.d(tag, String.valueOf(msg));
    }

    public static void d(String tag, String msg, Throwable tr) {
        if (PRINT_LOG)
            Log.d(tag, String.valueOf(msg), tr);
    }

    public static void v(String tag, String msg) {
        if (PRINT_LOG)
            Log.v(tag, String.valueOf(msg));
    }

    public static void v(String tag, String msg, Throwable tr) {
        if (PRINT_LOG)
            Log.v(tag, String.valueOf(msg), tr);
    }

    public static void e(String tag, String msg) {
        if (PRINT_LOG)
            Log.e(tag, String.valueOf(msg));
    }

    public static void e(String tag, String msg, Throwable tr) {
        if (PRINT_LOG)
            Log.e(tag, String.valueOf(msg), tr);
    }

    public static void i(String tag, String msg) {
        if (PRINT_LOG)
            Log.i(tag, String.valueOf(msg));
    }

    public static void i(String tag, String msg, Throwable tr) {
        if (PRINT_LOG)
            Log.i(tag, String.valueOf(msg), tr);
    }

    public static void w(String tag, String msg) {
        if (PRINT_LOG)
            Log.w(tag, String.valueOf(msg));
    }

    public static void w(String tag, String msg, Throwable tr) {
        if (PRINT_LOG)
            Log.w(tag, String.valueOf(msg), tr);
    }

    public static void printStackTrace(Throwable exception) {
        if (PRINT_LOG && exception != null)
            exception.printStackTrace();
    }

}
