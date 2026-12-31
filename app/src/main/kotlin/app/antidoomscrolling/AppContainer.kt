package app.antidoomscrolling

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import app.antidoomscrolling.accessibility.BlockEnforcerImpl
import app.antidoomscrolling.accessibility.BlockOverlay
import app.antidoomscrolling.accessibility.BrowserContentReader
import app.antidoomscrolling.accessibility.GuardAccessibilityService
import app.antidoomscrolling.application.engine.BlockVerdict
import app.antidoomscrolling.application.engine.EngineEvent
import app.antidoomscrolling.application.engine.EnginePhase
import app.antidoomscrolling.application.engine.EngineState
import app.antidoomscrolling.application.engine.ProtectionEngine
import app.antidoomscrolling.application.ports.UsageHistory
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.crypto.AckValidator
import app.antidoomscrolling.crypto.DsAck
import app.antidoomscrolling.crypto.DsBind
import app.antidoomscrolling.crypto.DsReq
import app.antidoomscrolling.crypto.MessageCodec
import app.antidoomscrolling.crypto.PendingChallenge
import app.antidoomscrolling.crypto.SignatureFormat
import app.antidoomscrolling.crypto.SignedContent
import app.antidoomscrolling.data.RoomEventLogSource
import app.antidoomscrolling.data.RoomPartnerCryptoStore
import app.antidoomscrolling.data.RoomStateStore
import app.antidoomscrolling.data.StoreQuarantine
import app.antidoomscrolling.data.db.AppDatabase
import app.antidoomscrolling.guard.GuardEvent
import app.antidoomscrolling.platform.AndroidGuardEnvironment
import app.antidoomscrolling.platform.AndroidPackageCatalog
import app.antidoomscrolling.platform.AndroidTimeSource
import app.antidoomscrolling.platform.AndroidUsageEventSource
import app.antidoomscrolling.platform.config.BrowserProfileLoader
import app.antidoomscrolling.platform.crypto.KeystoreKeyManager
import app.antidoomscrolling.platform.crypto.KeystoreSigner
import app.antidoomscrolling.platform.crypto.KeystoreVerifier
import app.antidoomscrolling.platform.crypto.SecureRandomNonceSource
import app.antidoomscrolling.pool.BrowserContentState
import app.antidoomscrolling.pool.BrowserProfile
import app.antidoomscrolling.pool.PackageClassifier
import app.antidoomscrolling.pool.PoolEvent
import app.antidoomscrolling.pool.PoolState
import app.antidoomscrolling.time.DayBoundary
import app.antidoomscrolling.time.TimeEvent
import app.antidoomscrolling.time.TimeStatus
import app.antidoomscrolling.time.TrustedClockState
import app.antidoomscrolling.unlock.AccessWindow
import app.antidoomscrolling.unlock.AccessWindowEvent
import app.antidoomscrolling.unlock.PartnerAuthorizer
import app.antidoomscrolling.unlock.TimerAuthorizer
import app.antidoomscrolling.unlock.UnlockRequest
import app.antidoomscrolling.unlock.UnlockRequestEvent
import app.antidoomscrolling.unlock.WindowSource
import app.antidoomscrolling.ui.JournalEntry
import app.antidoomscrolling.ui.PermissionKind
import app.antidoomscrolling.ui.PermissionStatus
import app.antidoomscrolling.ui.PoolAppItem
import app.antidoomscrolling.ui.TimerPhase
import app.antidoomscrolling.ui.UnlockUiState
import java.util.UUID
import app.antidoomscrolling.watchdog.AppDeviceAdminReceiver
import app.antidoomscrolling.watchdog.NotifierImpl
import app.antidoomscrolling.watchdog.PackageAddedReceiver
import app.antidoomscrolling.watchdog.WatchdogService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase = AppDatabase.create(appContext)
    val stateStore: RoomStateStore = RoomStateStore(database)
    val eventLogSource: RoomEventLogSource = RoomEventLogSource(database)
    val partnerCryptoStore: RoomPartnerCryptoStore = RoomPartnerCryptoStore(database)
    val usageHistory: UsageHistory = object : UsageHistory {
        override suspend fun readSince(fromWall: WallMs) =
            if (guardEnvironment.sample().usageStatsGranted) {
                val now = timeSource.wall()
                val effectiveFrom = if (fromWall.epochMs > 0L) {
                    fromWall
                } else {
                    WallMs((now.epochMs - INITIAL_USAGE_LOOKBACK_MS).coerceAtLeast(0L))
                }
                usageEventSource.readEventsSince(effectiveFrom, now)
            } else {
                emptyList()
            }
    }
    val storeQuarantine: StoreQuarantine = StoreQuarantine(appContext)

    val timeSource: AndroidTimeSource = AndroidTimeSource(appContext)
    val usageEventSource: AndroidUsageEventSource = AndroidUsageEventSource(appContext)
    val packageCatalog: AndroidPackageCatalog = AndroidPackageCatalog(appContext)

    val keyManager: KeystoreKeyManager = KeystoreKeyManager()
    val signer: KeystoreSigner = KeystoreSigner(keyManager)
    val verifier: KeystoreVerifier = KeystoreVerifier()
    val nonceSource: SecureRandomNonceSource = SecureRandomNonceSource()
    val ackValidator: AckValidator = AckValidator(verifier)
    val partnerAuthorizer: PartnerAuthorizer = PartnerAuthorizer(ackValidator)
    val timerAuthorizer: TimerAuthorizer = TimerAuthorizer()

    val notifier: NotifierImpl = NotifierImpl(appContext)
    val blockOverlay: BlockOverlay = BlockOverlay(
        context = appContext,
        onGoHome = { blockEnforcer.goHome() },
        onOpenApp = {
            appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                appContext.startActivity(intent)
            }
        },
    )
    val blockEnforcer: BlockEnforcerImpl = BlockEnforcerImpl(
        serviceProvider = { GuardAccessibilityService.activeInstance },
        overlay = blockOverlay,
        isForegroundPackageBlocked = {
            val pkg = GuardAccessibilityService.lastForegroundPackage
            val browserTargetBlocked =
                GuardAccessibilityService.lastBrowserContentState == BrowserContentState.TARGET_DOMAIN &&
                    engine.blockPolicy.verdict is BlockVerdict.Blocked
            pkg != null &&
                pkg != appContext.packageName &&
                (engine.blockPolicy.evaluate(pkg) is BlockVerdict.Blocked || browserTargetBlocked)
        },
    )

    val guardEnvironment: AndroidGuardEnvironment = AndroidGuardEnvironment(
        context = appContext,
        deviceAdminComponent = ComponentName(appContext, AppDeviceAdminReceiver::class.java),
        accessibilityServiceComponent = ComponentName(appContext, GuardAccessibilityService::class.java),
        isAccessibilityConnected = { GuardAccessibilityService.isConnected },
        isTimeTrusted = { engine.currentState.clock.status is TimeStatus.Trusted },
        isStoreHealthy = { !engine.currentState.pendingCommitRetry },
    )

    val journalEntries: StateFlow<List<JournalEntry>> = eventLogSource
        .observeRecent(limit = JOURNAL_LIMIT)
        .map { rows ->
            rows.map { row ->
                JournalEntry(
                    id = row.id,
                    tsTrustedMs = row.tsTrustedMs,
                    eventType = row.eventType,
                    payloadSummary = row.payloadJson,
                )
            }
        }
        .stateIn(
            scope = applicationScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
            initialValue = emptyList(),
        )

    private val browserProfiles: List<BrowserProfile> = runCatching {
        BrowserProfileLoader.load(appContext)
    }.getOrDefault(emptyList())

    val engine: ProtectionEngine = buildEngine()

    private val _permissionStatus = MutableStateFlow(PermissionStatus())
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _unlockState = MutableStateFlow(UnlockUiState())
    val unlockState: StateFlow<UnlockUiState> = _unlockState.asStateFlow()

    private val _poolApps = MutableStateFlow<List<PoolAppItem>>(emptyList())
    val poolApps: StateFlow<List<PoolAppItem>> = _poolApps.asStateFlow()

    private val domainPrefs = appContext.getSharedPreferences(DOMAIN_PREFS_NAME, Context.MODE_PRIVATE)
    private var domainStatsDayId: String = ""
    private var activeTrackedDomain: String? = null
    private var activeDomainStartUptimeMs: Long = 0L

    private val _domainUsageMs = MutableStateFlow<Map<String, Long>>(emptyMap())
    val domainUsageMs: StateFlow<Map<String, Long>> = _domainUsageMs.asStateFlow()

    private fun ensureDomainDay(dayIdValue: String) {
        if (domainStatsDayId == dayIdValue) return
        domainStatsDayId = dayIdValue
        val savedDay = domainPrefs.getString(KEY_DOMAIN_DAY, null)
        if (savedDay != dayIdValue) {
            domainPrefs.edit().clear().putString(KEY_DOMAIN_DAY, dayIdValue).apply()
            _domainUsageMs.value = emptyMap()
        } else {
            val loaded = mutableMapOf<String, Long>()
            for ((k, v) in domainPrefs.all) {
                if (k.startsWith(KEY_DOMAIN_PREFIX) && v is Long && v > 0L) {
                    loaded[k.removePrefix(KEY_DOMAIN_PREFIX)] = v
                }
            }
            _domainUsageMs.value = loaded
        }
    }

    private fun flushActiveDomainUsage(nowUptimeMs: Long = timeSource.uptime().value) {
        val dayId = engine.currentState.clock.lastKnownDayId.value
        ensureDomainDay(dayId)
        val domain = activeTrackedDomain ?: return
        val deltaMs = (nowUptimeMs - activeDomainStartUptimeMs).coerceAtLeast(0L)
        activeDomainStartUptimeMs = nowUptimeMs
        if (deltaMs <= 0L) return
        val currentMap = _domainUsageMs.value.toMutableMap()
        val updatedTotal = (currentMap[domain] ?: 0L) + deltaMs
        currentMap[domain] = updatedTotal
        _domainUsageMs.value = currentMap
        domainPrefs.edit().putLong(KEY_DOMAIN_PREFIX + domain, updatedTotal).apply()
    }

    fun refreshPoolApps(poolOverride: Set<String>? = null) {
        val pooledSet = poolOverride ?: engine.currentState.pool.poolPackages
        val browsers = engine.currentState.pool.knownBrowserPackages
        val selfPkg = appContext.packageName
        val items = packageCatalog.installedApps()
            .asSequence()
            .filter { it.packageName != selfPkg }
            .map { app ->
                val category = PackageClassifier.classify(app.packageName, browsers)
                PoolAppItem(
                    packageName = app.packageName,
                    label = app.label,
                    isPooled = app.packageName in pooledSet,
                    category = category.name,
                )
            }
            .sortedWith(
                compareByDescending<PoolAppItem> { it.isPooled }
                    .thenBy { it.category != "SOCIAL_OR_VIDEO" }
                    .thenBy { it.label.lowercase() },
            )
            .toList()
        _poolApps.value = items
    }

    fun requestDailyLimitChange(newLimitMinutes: Int) {
        val clampedMinutes = newLimitMinutes.coerceIn(5, 480)
        val newLimitMs = clampedMinutes * 60_000L
        val currentLimitMs = engine.currentState.pool.dailyLimitMs
        if (newLimitMs == currentLimitMs) return
        val windowOpen = engine.currentState.accessWindow is AccessWindow.Open
        if (newLimitMs > currentLimitMs && !windowOpen) {
            logAudit(
                "limit_increase_blocked",
                """{"currentMinutes":${currentLimitMs / 60_000L},"requestedMinutes":$clampedMinutes}""",
            )
            return
        }
        applicationScope.launch {
            engine.enqueue(EngineEvent.ChangePolicy(newDailyLimitMs = newLimitMs))
        }
    }

    fun setAppPooled(packageName: String, pooled: Boolean) {
        val current = engine.currentState.pool.poolPackages
        val updated = if (pooled) current + packageName else current - packageName
        if (updated == current) return
        refreshPoolApps(poolOverride = updated)
        logAudit("pool_app_updated", """{"package":"$packageName","pooled":$pooled}""")
        applicationScope.launch {
            engine.enqueue(EngineEvent.Pool(PoolEvent.PoolPackagesChanged(updated)))
        }
    }

    private var partnerPublicKeyBytes: ByteArray? = null
    private var activeChallenge: PendingChallenge? = null
    private var pendingPartnerRequest: DsReq? = null
    private val usedNoncesHex: MutableSet<String> = mutableSetOf()

    fun approvePendingPartnerRequest() {
        val req = pendingPartnerRequest ?: return
        keyManager.ensureKeyPair(requireUserAuthentication = false)
        val signedBytes = SignedContent.build(
            prefix = DsAck.PREFIX,
            version = req.version,
            requestId = req.requestId,
            nonce = req.nonce,
            expiresAtTrustedMs = req.expiresAtTrustedMs,
        )
        val der = signer.sign(signedBytes)
        when (val rawResult = SignatureFormat.derToRaw64(der)) {
            is DomainResult.Failure -> {
                _unlockState.value = _unlockState.value.copy(
                    statusMessage = appContext.getString(
                        R.string.status_signature_encode_failed,
                        rawResult.error.toString(),
                    ),
                )
            }
            is DomainResult.Success -> {
                val encodedAck = MessageCodec.encode(
                    DsAck(
                        requestId = req.requestId,
                        nonce = req.nonce,
                        expiresAtTrustedMs = req.expiresAtTrustedMs,
                        signatureRaw64 = rawResult.value,
                        version = req.version,
                    ),
                )
                pendingPartnerRequest = null
                _unlockState.value = _unlockState.value.copy(
                    outboundQrPayload = encodedAck,
                    pendingSignRequestId = null,
                    statusMessage = appContext.getString(R.string.status_ack_signed),
                )
                logAudit("partner_ack_signed", """{"requestId":"${req.requestId}"}""")
            }
        }
    }

    fun dismissPendingPartnerRequest() {
        pendingPartnerRequest = null
        _unlockState.value = _unlockState.value.copy(
            pendingSignRequestId = null,
            statusMessage = appContext.getString(R.string.status_partner_request_dismissed),
        )
    }

    private fun logAudit(eventType: String, payloadJson: String) {
        val ts = engine.currentState.clock.lastTrusted.epochMs
        applicationScope.launch {
            eventLogSource.append(
                tsTrustedMs = ts,
                eventType = eventType,
                payloadJson = payloadJson,
            )
        }
    }

    private fun syncUnlockState() {
        val req = engine.currentState.unlockRequest
        val win = engine.currentState.accessWindow
        val (phase, timerMs) = when (req) {
            is UnlockRequest.Pending -> TimerPhase.PENDING to req.remainingMs
            is UnlockRequest.Ready -> TimerPhase.READY to req.expiresInMs
            else -> TimerPhase.IDLE to 0L
        }
        val (windowOpen, windowMs, windowSource) = when (win) {
            is AccessWindow.Open -> Triple(true, win.remainingMs, win.source.name)
            AccessWindow.Closed -> Triple(false, 0L, null)
        }
        _unlockState.value = _unlockState.value.copy(
            timerPhase = phase,
            timerRemainingMs = timerMs,
            accessWindowOpen = windowOpen,
            accessWindowRemainingMs = windowMs,
            accessWindowSource = windowSource,
        )
    }

    fun cancelUnlockRequest() {
        applicationScope.launch {
            engine.enqueue(EngineEvent.Unlock(UnlockRequestEvent.Cancel))
            engine.drain()
            syncUnlockState()
        }
        _unlockState.value = _unlockState.value.copy(
            statusMessage = appContext.getString(R.string.status_unlock_request_cancelled),
        )
        logAudit("unlock_request_cancelled", "{}")
    }

    fun generateBindQr() {
        val publicKey = keyManager.ensureKeyPair(requireUserAuthentication = false)
        val nonce = nonceSource.nextNonce(16)
        val encoded = MessageCodec.encode(
            DsBind(
                publicKeyBytes = publicKey.encoded,
                nonce = nonce,
            ),
        )
        _unlockState.value = _unlockState.value.copy(
            outboundQrPayload = encoded,
            statusMessage = appContext.getString(R.string.status_bind_qr_generated),
        )
    }

    fun generateRequestQr() {
        val requestId = UUID.randomUUID().toString()
        val nonce = nonceSource.nextNonce(16)
        val expiresAtTrustedMs = engine.currentState.clock.lastTrusted.epochMs + REQUEST_TTL_MS
        activeChallenge = PendingChallenge(
            requestId = requestId,
            nonce = nonce,
            expiresAtTrustedMs = expiresAtTrustedMs,
        )
        applicationScope.launch {
            partnerCryptoStore.saveActiveChallenge(
                requestId = requestId,
                nonce = nonce,
                expiresAtTrustedMs = expiresAtTrustedMs,
            )
        }
        val encoded = MessageCodec.encode(
            DsReq(
                requestId = requestId,
                nonce = nonce,
                expiresAtTrustedMs = expiresAtTrustedMs,
            ),
        )
        _unlockState.value = _unlockState.value.copy(
            outboundQrPayload = encoded,
            statusMessage = appContext.getString(R.string.status_request_qr_generated),
        )
    }

    fun onBiometricVerified() {
        val uptime = timeSource.uptime()
        val bootCount = timeSource.bootCount()
        val request = engine.currentState.unlockRequest
        applicationScope.launch {
            val window = timerAuthorizer.authorize(
                request = request,
                windowDurationMs = DEFAULT_UNLOCK_WINDOW_MS,
                uptimeMs = uptime,
                bootCount = bootCount,
            )
            if (window != null) {
                engine.enqueue(EngineEvent.Unlock(UnlockRequestEvent.Consume))
                engine.enqueue(
                    EngineEvent.Window(
                        AccessWindowEvent.OpenRequested(
                            durationMs = window.remainingMs,
                            source = WindowSource.TIMER,
                            uptimeMs = uptime,
                            bootCount = bootCount,
                        ),
                    ),
                )
                _unlockState.value = _unlockState.value.copy(
                    statusMessage = appContext.getString(R.string.status_access_window_timer),
                )
                logAudit("access_window_opened", """{"source":"TIMER","durationMs":${window.remainingMs}}""")
            } else {
                val requestId = UUID.randomUUID().toString()
                engine.enqueue(
                    EngineEvent.Unlock(
                        UnlockRequestEvent.Create(
                            id = requestId,
                            delayMs = DEFAULT_TIMER_DELAY_MS,
                            readyWindowDurationMs = DEFAULT_READY_WINDOW_MS,
                            uptimeMs = uptime,
                            bootCount = bootCount,
                        ),
                    ),
                )
                _unlockState.value = _unlockState.value.copy(
                    statusMessage = appContext.getString(R.string.status_timer_request_started),
                )
                logAudit("unlock_request_started", """{"requestId":"$requestId","source":"TIMER"}""")
            }
        }
    }

    fun onPartnerQrScanned(encoded: String) {
        when (val decoded = MessageCodec.decode(encoded)) {
            is DomainResult.Failure -> {
                _unlockState.value = _unlockState.value.copy(
                    statusMessage = appContext.getString(
                        R.string.status_qr_rejected,
                        decoded.error.toString(),
                    ),
                )
            }
            is DomainResult.Success -> when (val msg = decoded.value) {
                is DsBind -> {
                    val nowTrustedMs = engine.currentState.clock.lastTrusted.epochMs
                    partnerPublicKeyBytes = msg.publicKeyBytes
                    applicationScope.launch {
                        partnerCryptoStore.savePartnerPublicKey(
                            publicKeyBytes = msg.publicKeyBytes,
                            boundAtTrustedMs = nowTrustedMs,
                        )
                    }
                    _unlockState.value = _unlockState.value.copy(
                        statusMessage = appContext.getString(R.string.status_partner_key_saved),
                    )
                    logAudit("partner_bound", """{"keyBytes":${msg.publicKeyBytes.size}}""")
                }
                is DsReq -> {
                    pendingPartnerRequest = msg
                    _unlockState.value = _unlockState.value.copy(
                        pendingSignRequestId = msg.requestId,
                        statusMessage = appContext.getString(R.string.status_partner_req_received),
                    )
                    logAudit("partner_req_received", """{"requestId":"${msg.requestId}"}""")
                }
                is DsAck -> {
                    val pubKey = partnerPublicKeyBytes
                    if (pubKey == null) {
                        _unlockState.value = _unlockState.value.copy(
                            statusMessage = appContext.getString(R.string.status_no_partner_key),
                        )
                        return
                    }
                    val nowTrustedMs = engine.currentState.clock.lastTrusted.epochMs
                    val result = partnerAuthorizer.authorize(
                        encodedAck = encoded,
                        activeChallenge = activeChallenge,
                        partnerPublicKeyBytes = pubKey,
                        usedNoncesHex = usedNoncesHex,
                        nowTrustedMs = nowTrustedMs,
                        windowDurationMs = DEFAULT_UNLOCK_WINDOW_MS,
                        uptimeMs = timeSource.uptime(),
                        bootCount = timeSource.bootCount(),
                    )
                    when (result) {
                        is DomainResult.Failure -> {
                            _unlockState.value = _unlockState.value.copy(
                                statusMessage = appContext.getString(
                                    R.string.status_partner_ack_rejected,
                                    result.error.toString(),
                                ),
                            )
                            logAudit("partner_ack_rejected", """{"reason":"${result.error}"}""")
                        }
                        is DomainResult.Success -> {
                            val (ack, window) = result.value
                            val nonceHex = ack.nonce.joinToString("") { "%02X".format(it) }
                            usedNoncesHex.add(nonceHex)
                            activeChallenge = null
                            applicationScope.launch {
                                partnerCryptoStore.clearActiveChallenge()
                                partnerCryptoStore.recordUsedNonceHex(
                                    nonceHex = nonceHex,
                                    usedAtTrustedMs = nowTrustedMs,
                                )
                                engine.enqueue(
                                    EngineEvent.Window(
                                        AccessWindowEvent.OpenRequested(
                                            durationMs = window.remainingMs,
                                            source = WindowSource.PARTNER,
                                            uptimeMs = timeSource.uptime(),
                                            bootCount = timeSource.bootCount(),
                                        ),
                                    ),
                                )
                            }
                            _unlockState.value = _unlockState.value.copy(
                                statusMessage = appContext.getString(R.string.status_access_window_partner),
                            )
                            logAudit("access_window_opened", """{"source":"PARTNER","durationMs":${window.remainingMs}}""")
                        }
                    }
                }
            }
        }
    }

    fun refreshPermissions() {
        val sample = guardEnvironment.sample()
        _permissionStatus.value = PermissionStatus(
            usageStatsGranted = sample.usageStatsGranted,
            accessibilityEnabled = sample.accessibilityEnabled,
            overlayGranted = sample.overlayGranted,
            deviceAdminActive = sample.deviceAdminActive,
            batteryOptimizationIgnored = sample.batteryOptimizationIgnored,
        )
        applicationScope.launch {
            engine.enqueue(EngineEvent.Guard(GuardEvent.EnvironmentSampled(sample)))
        }
    }

    fun openPermissionSettings(kind: PermissionKind, activity: Activity? = null) {
        val launcherContext: Context = activity ?: appContext
        if (kind == PermissionKind.DEVICE_ADMIN) {
            val adminIntent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(
                    DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                    ComponentName(appContext, AppDeviceAdminReceiver::class.java),
                )
            }
            if (activity == null) {
                adminIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                launcherContext.startActivity(adminIntent)
            }.isSuccess
            if (!started) {
                val adminListIntent = Intent().apply {
                    component = ComponentName(
                        "com.android.settings",
                        "com.android.settings.Settings\$DeviceAdminSettingsActivity",
                    )
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val fallbackStarted = runCatching {
                    launcherContext.startActivity(adminListIntent)
                }.isSuccess
                if (!fallbackStarted) {
                    val securityIntent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                        if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { launcherContext.startActivity(securityIntent) }
                }
            }
            return
        }

        if (kind == PermissionKind.BATTERY_OPTIMIZATION) {
            val directIntent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${appContext.packageName}"),
            ).apply {
                if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                launcherContext.startActivity(directIntent)
            }.isSuccess
            if (!started) {
                val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { launcherContext.startActivity(listIntent) }.getOrNull()
            }
            return
        }

        val intent = when (kind) {
            PermissionKind.USAGE_STATS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            PermissionKind.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            PermissionKind.OVERLAY -> Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${appContext.packageName}"),
            )
            PermissionKind.BATTERY_OPTIMIZATION -> return
            PermissionKind.DEVICE_ADMIN -> return
        }.apply {
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launcherContext.startActivity(intent)
    }

    fun completeOnboarding() {
        if (engine.currentState.phase == EnginePhase.ACTIVE) return
        applicationScope.launch {
            engine.enqueue(EngineEvent.CompleteOnboarding)
        }
        logAudit("onboarding_completed", "{}")
    }

    private fun buildEngine(): ProtectionEngine {
        val wall = timeSource.wall()
        val uptime = timeSource.uptime()
        val bootCount = timeSource.bootCount()
        val zoneId = timeSource.zoneId()
        val trusted = TrustedInstant(wall.epochMs)
        val dayId = DayBoundary.dayIdFor(trusted, zoneId)
        val initialClock = TrustedClockState(
            wallAnchor = wall,
            uptimeAnchor = uptime,
            bootCount = bootCount,
            lastTrusted = trusted,
            lastAccountedUptime = uptime,
            untrustedExitTrusted = null,
            lastKnownDayId = dayId,
            status = TimeStatus.Trusted,
            zoneId = zoneId,
        )
        val initialState = EngineState(
            clock = initialClock,
            pool = PoolState(
                currentDayId = dayId,
                poolPackages = emptySet(),
                knownBrowserPackages = browserProfiles.map { it.packageName }.toSet(),
            ),
        )
        return ProtectionEngine(
            initialState = initialState,
            stateStore = stateStore,
            notifier = notifier,
            blockEnforcer = blockEnforcer,
            usageHistory = usageHistory,
        )
    }

    fun start() {
        GuardAccessibilityService.currentPolicyProvider = { engine.blockPolicy }
        GuardAccessibilityService.browserContentReader = BrowserContentReader(
            browserProfiles.associateBy { it.packageName },
        )
        GuardAccessibilityService.onBrowserContentChanged = { pkg, contentState, matchedDomain ->
            val nowUptimeMs = timeSource.uptime().value
            flushActiveDomainUsage(nowUptimeMs)
            if (contentState == BrowserContentState.TARGET_DOMAIN && !matchedDomain.isNullOrBlank()) {
                activeTrackedDomain = matchedDomain
                activeDomainStartUptimeMs = nowUptimeMs
            } else {
                activeTrackedDomain = null
            }
            val nowTrusted = engine.currentState.clock.lastTrusted
            val zoneId = timeSource.zoneId()
            applicationScope.launch {
                engine.enqueue(
                    EngineEvent.Pool(
                        PoolEvent.BrowserContent(
                            packageName = pkg,
                            contentState = contentState,
                            timestamp = nowTrusted,
                            zoneId = zoneId,
                        ),
                    ),
                )
            }
        }
        GuardAccessibilityService.isSettingsGuardWindowOpen = {
            engine.currentState.settingsGuardWindowOpen ||
                engine.currentState.accessWindow is AccessWindow.Open ||
                engine.currentState.phase == EnginePhase.ONBOARDING
        }
        GuardAccessibilityService.onSettingsTamperAttempt = { kind ->
            logAudit("settings_tamper_attempt", """{"kind":"${kind.name}"}""")
            applicationScope.launch {
                engine.enqueue(
                    EngineEvent.Custom(
                        name = "settings_tamper_attempt",
                        payload = kind.name,
                    ),
                )
            }
        }
        GuardAccessibilityService.onBlockedAppAttempt = { reasons ->
            blockEnforcer.showOverlay(reasons)
        }
        GuardAccessibilityService.onConnectionChanged = { connected ->
            applicationScope.launch {
                val sample = guardEnvironment.sample()
                engine.enqueue(
                    EngineEvent.SignalsUpdated(
                        accessibilityConnected = connected,
                        overlayAvailable = sample.overlayGranted,
                    ),
                )
            }
        }
        PackageAddedReceiver.onPackageAdded = { packageName ->
            logAudit("package_added", """{"package":"$packageName"}""")
            applicationScope.launch {
                val browsers = engine.currentState.pool.knownBrowserPackages
                if (PackageClassifier.shouldAutoPool(packageName, browsers)) {
                    val updated = engine.currentState.pool.poolPackages + packageName
                    engine.enqueue(EngineEvent.Pool(PoolEvent.PoolPackagesChanged(updated)))
                    logAudit("pool_app_auto_added", """{"package":"$packageName"}""")
                    refreshPoolApps(poolOverride = updated)
                } else {
                    refreshPoolApps()
                }
            }
        }

        engine.start(applicationScope)
        var lastBlocked = false
        applicationScope.launch {
            engine.snapshots.collect { snapshot ->
                syncUnlockState()
                val isBlocked = snapshot.blockReasons.isNotEmpty()
                if (isBlocked != lastBlocked) {
                    lastBlocked = isBlocked
                    if (isBlocked) {
                        val reasonsJson = snapshot.blockReasons.joinToString(",") { """"$it"""" }
                        logAudit("apps_blocked", """{"reasons":[$reasonsJson]}""")
                    } else {
                        logAudit("apps_unblocked", "{}")
                    }
                }
            }
        }
        refreshPermissions()
        applicationScope.launch {
            partnerPublicKeyBytes = partnerCryptoStore.loadPartnerPublicKey()
            usedNoncesHex.addAll(partnerCryptoStore.loadUsedNoncesHex())
            val bootEvent = TimeEvent.Boot(
                bootCount = timeSource.bootCount(),
                uptime = timeSource.uptime(),
                wall = timeSource.wall(),
                networkTime = timeSource.networkTimeOrNull(),
                autoTimeEnabled = timeSource.isAutoTimeEnabled(),
                autoTimeZoneEnabled = timeSource.isAutoTimeZoneEnabled(),
                zoneId = timeSource.zoneId(),
            )
            engine.startup(bootEvent)
            ensureDomainDay(engine.currentState.clock.lastKnownDayId.value)
            val storedChallenge = partnerCryptoStore.loadActiveChallenge()
            if (storedChallenge != null) {
                val nowTrustedMs = engine.currentState.clock.lastTrusted.epochMs
                if (storedChallenge.expiresAtTrustedMs > nowTrustedMs) {
                    activeChallenge = PendingChallenge(
                        requestId = storedChallenge.requestId,
                        nonce = storedChallenge.nonce,
                        expiresAtTrustedMs = storedChallenge.expiresAtTrustedMs,
                    )
                } else {
                    partnerCryptoStore.clearActiveChallenge()
                }
            }
            refreshPoolApps()
        }

        WatchdogService.hooks = WatchdogService.Hooks(
            onTick = {
                applicationScope.launch {
                    val uptime = timeSource.uptime()
                    val bootCount = timeSource.bootCount()
                    val wall = timeSource.wall()
                    val zoneId = timeSource.zoneId()
                    flushActiveDomainUsage(uptime.value)
                    engine.enqueue(
                        EngineEvent.Time(
                            TimeEvent.Tick(
                                uptime = uptime,
                                bootCount = bootCount,
                            ),
                        ),
                    )
                    engine.enqueue(
                        EngineEvent.Unlock(
                            UnlockRequestEvent.Tick(
                                uptimeMs = uptime,
                                bootCount = bootCount,
                            ),
                        ),
                    )
                    engine.enqueue(
                        EngineEvent.Window(
                            AccessWindowEvent.Tick(
                                uptimeMs = uptime,
                                bootCount = bootCount,
                            ),
                        ),
                    )
                    if (guardEnvironment.sample().usageStatsGranted) {
                        val cursorWall = engine.currentState.pool.cursor.safeReplayFromWall
                        val fromWall = if (cursorWall.epochMs > 0L) {
                            cursorWall
                        } else {
                            WallMs((wall.epochMs - INITIAL_USAGE_LOOKBACK_MS).coerceAtLeast(0L))
                        }
                        val events = usageEventSource.readEventsSince(fromWall, wall)
                        if (events.isNotEmpty()) {
                            val offsetMs = engine.currentState.clock.lastTrusted.epochMs - wall.epochMs
                            engine.enqueue(
                                EngineEvent.Pool(
                                    PoolEvent.UsageBatch(
                                        events = events,
                                        zoneId = zoneId,
                                        wallToTrustedOffsetMs = offsetMs,
                                    ),
                                ),
                            )
                        }
                    }
                }
            },
            pollIntervalMs = { engine.blockPolicy.mode.pollIntervalMs },
        )

        try {
            WatchdogService.start(appContext)
        } catch (_: IllegalStateException) {
            // Foreground service start may be restricted during background process creation.
        }
    }

    private companion object {
        const val JOURNAL_LIMIT = 50
        const val INITIAL_USAGE_LOOKBACK_MS = 60L * 60L * 1000L
        const val REQUEST_TTL_MS = 5L * 60L * 1000L
        const val DEFAULT_UNLOCK_WINDOW_MS = 15L * 60L * 1000L
        const val DEFAULT_TIMER_DELAY_MS = 10L * 60L * 1000L
        const val DEFAULT_READY_WINDOW_MS = 5L * 60L * 1000L
        const val DOMAIN_PREFS_NAME = "domain_usage_prefs"
        const val KEY_DOMAIN_DAY = "day_id"
        const val KEY_DOMAIN_PREFIX = "dom_"
    }
}
