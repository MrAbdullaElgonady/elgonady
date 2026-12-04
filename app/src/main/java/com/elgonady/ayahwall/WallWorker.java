package com.elgonady.ayahwall;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

public class WallWorker extends Worker {
    public WallWorker(@NonNull Context c, @NonNull WorkerParameters p) { super(c, p); }
    @NonNull @Override public Result doWork() {
        try { Applier.applyIfDue(getApplicationContext()); return Result.success(); }
        catch (Exception e) { return Result.retry(); }
    }
}
