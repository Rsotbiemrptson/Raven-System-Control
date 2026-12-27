package dev.odin.controls;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.os.Handler;
import android.os.Looper;

/** Short bounded startup requests; no foreground service or continuous polling. */
public final class TileStartupJob extends JobService {
 @Override public boolean onStartJob(JobParameters params){
  TileStartup.job(this,params,()->new Handler(Looper.getMainLooper()).post(()->jobFinished(params,false)));
  return true;
 }
 @Override public boolean onStopJob(JobParameters params){return false;}
}
