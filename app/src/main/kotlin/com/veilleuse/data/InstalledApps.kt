package com.veilleuse.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** [hasLauncherIcon] is false for system parts that can notify but can't be opened. */
data class InstalledApp(val packageName: String, val label: String, val hasLauncherIcon: Boolean)

/**
 * The apps that Android lets us see, sorted by name. [known] adds packages that have a rule or a
 * notification: the system hides some of them, and then only the package name is available.
 */
suspend fun installedApps(context: Context, known: Set<String>): List<InstalledApp> = withContext(Dispatchers.IO) {
    val packages = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val launchable = packages.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
        .mapTo(HashSet()) { it.activityInfo.packageName }
    val visible = packages.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
        .map { InstalledApp(it.packageName, it.loadLabel(packages).toString(), it.packageName in launchable) }
    val hidden = (known - visible.mapTo(HashSet()) { it.packageName }).map { InstalledApp(it, it, false) }
    val collator = Collator.getInstance()
    (visible + hidden)
        .filter { it.packageName != context.packageName }
        .sortedWith { a, b -> collator.compare(a.label, b.label) }
}
