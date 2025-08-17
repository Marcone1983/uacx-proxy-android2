package net.growverse.uacxproxy

import android.content.*

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
        intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED) {
      ProxyService.start(context)
    }
  }
}
