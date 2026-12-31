package app.antidoomscrolling.watchdog

import android.app.admin.DeviceAdminReceiver

/**
 * Minimal Device Admin receiver used strictly to hold active admin status
 * so uninstallation requires the explicit in-app flow.
 */
class AppDeviceAdminReceiver : DeviceAdminReceiver()
