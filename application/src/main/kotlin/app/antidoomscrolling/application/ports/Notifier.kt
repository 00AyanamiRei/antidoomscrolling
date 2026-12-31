package app.antidoomscrolling.application.ports

import app.antidoomscrolling.common.engine.NotificationKind

interface Notifier {
    fun notify(kind: NotificationKind)
}
