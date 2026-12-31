package app.antidoomscrolling.ui.unlock

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import app.antidoomscrolling.ui.R
import app.antidoomscrolling.ui.UnlockUiState

@Composable
fun UnlockScreen(
    unlockState: UnlockUiState = UnlockUiState(),
    onBiometricVerified: () -> Unit = {},
    onCancelUnlockRequest: () -> Unit = {},
    onGenerateBindQr: () -> Unit = {},
    onGenerateRequestQr: () -> Unit = {},
    onQrScanned: (String) -> Unit = {},
    onApprovePartnerRequest: () -> Unit = {},
    onDismissPartnerRequest: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val outboundQrPayload = unlockState.outboundQrPayload
    val statusMessage = unlockState.statusMessage
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val biometricTitle = stringResource(R.string.unlock_biometric_title)
    val biometricSubtitle = stringResource(R.string.unlock_biometric_subtitle)
    val biometricOkText = stringResource(R.string.unlock_biometric_ok)
    val biometricUnavailableText = stringResource(R.string.unlock_biometric_unavailable)

    var biometricStatus by remember { mutableStateOf<String?>(null) }
    var showScanner by remember { mutableStateOf(false) }
    var lastScannedLength by remember { mutableStateOf<Int?>(null) }

    val qrBitmap = remember(outboundQrPayload) {
        outboundQrPayload?.let { QrCodeGenerator.encodeToBitmap(it, sizePx = 512) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.unlock_title),
            style = MaterialTheme.typography.headlineMedium,
        )

        UnlockStatusCard(
            unlockState = unlockState,
            onCancelRequest = onCancelUnlockRequest,
        )

        if (unlockState.pendingSignRequestId != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.unlock_partner_approve_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Button(
                        onClick = {
                            if (activity != null && BiometricAuth.canAuthenticate(context)) {
                                BiometricAuth.authenticate(
                                    activity = activity,
                                    title = biometricTitle,
                                    subtitle = biometricSubtitle,
                                    onSuccess = {
                                        biometricStatus = biometricOkText
                                        onApprovePartnerRequest()
                                    },
                                    onError = { msg ->
                                        biometricStatus = msg
                                    },
                                )
                            } else {
                                biometricStatus = biometricUnavailableText
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = stringResource(R.string.unlock_partner_approve_action))
                    }
                    OutlinedButton(
                        onClick = onDismissPartnerRequest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = stringResource(R.string.unlock_partner_reject_action))
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.unlock_timer_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                Button(
                    onClick = {
                        if (activity != null && BiometricAuth.canAuthenticate(context)) {
                            BiometricAuth.authenticate(
                                activity = activity,
                                title = biometricTitle,
                                subtitle = biometricSubtitle,
                                onSuccess = {
                                    biometricStatus = biometricOkText
                                    onBiometricVerified()
                                },
                                onError = { msg ->
                                    biometricStatus = msg
                                },
                            )
                        } else {
                            biometricStatus = biometricUnavailableText
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.unlock_timer_action))
                }
                if (biometricStatus != null) {
                    Text(
                        text = biometricStatus.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.unlock_partner_section),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(220.dp),
                    )
                }
                OutlinedButton(
                    onClick = onGenerateBindQr,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.unlock_generate_qr))
                }
                OutlinedButton(
                    onClick = onGenerateRequestQr,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.unlock_generate_req_qr))
                }
                OutlinedButton(
                    onClick = { showScanner = !showScanner },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            if (showScanner) R.string.unlock_hide_scanner else R.string.unlock_scan_qr,
                        ),
                    )
                }
                if (statusMessage != null) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (showScanner) {
                    QrScannerView(
                        onQrScanned = { payload ->
                            showScanner = false
                            lastScannedLength = payload.length
                            onQrScanned(payload)
                        },
                    )
                }
                if (lastScannedLength != null) {
                    Text(
                        text = stringResource(
                            R.string.unlock_qr_received_format,
                            lastScannedLength ?: 0,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.unlock_qr_help_title),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = stringResource(R.string.unlock_qr_help_bind),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.unlock_qr_help_request),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.unlock_qr_help_scan),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
