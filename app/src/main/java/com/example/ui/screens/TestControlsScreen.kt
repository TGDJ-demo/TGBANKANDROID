package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.DemoBadge
import com.example.ui.theme.BankBlueAccent
import com.example.ui.theme.BankErrorRed
import com.example.ui.theme.BankIceBlue
import com.example.ui.theme.BankMagenta
import com.example.ui.theme.BankNavyDark
import com.example.ui.theme.BankNavyPrimary
import com.example.ui.theme.BankTeal
import com.example.ui.theme.BankTextPrimary
import com.example.ui.theme.BankTextSecondary
import com.example.viewmodel.BankViewModel

@Composable
fun TestControlsScreen(
  viewModel: BankViewModel
) {
  val testControls by viewModel.testControls.collectAsState()
  val userMessage by viewModel.userMessage.collectAsState()
  val lastApiResponse by viewModel.lastApiResponse.collectAsState()
  var idleLogoutTimeoutText by remember(testControls.idleLogoutTimeoutSeconds) {
    mutableStateOf(testControls.idleLogoutTimeoutSeconds.toString())
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.linearGradient(
          listOf(
            androidx.compose.material3.MaterialTheme.colorScheme.background,
            BankIceBlue.copy(alpha = 0.42f),
            BankTeal.copy(alpha = 0.06f),
            BankMagenta.copy(alpha = 0.05f)
          )
        )
      )
      .verticalScroll(rememberScrollState())
      .padding(16.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column {
        Text(
          text = "Test Controls & Edge Cases",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground
        )
        Text(
          text = "Deterministic simulation for TestGrid mobile automation",
          fontSize = 11.sp,
          color = BankTextSecondary
        )
      }
      DemoBadge()
    }

    Spacer(modifier = Modifier.height(16.dp))

    Card(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("test_controls_card"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        Text(
          "Simulation Overrides",
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Toggle deterministic failure modes to verify Appium test suites and error UI states.",
          fontSize = 12.sp,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        TestToggleRow(
          title = "Chaos Mode",
          subtitle = "Adds randomized API latency and a 25% simulated API failure rate. Demo only.",
          checked = testControls.chaosModeEnabled,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(chaosModeEnabled = it)) },
          testTag = "toggle_chaos_mode"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        TestToggleRow(
          title = "Simulate Idle Session Timeout",
          subtitle = "Sign out after the configured period without interaction. Off by default.",
          checked = testControls.simulateIdleLogout,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(simulateIdleLogout = it)) },
          testTag = "toggle_chaos_idle_logout"
        )
        if (testControls.simulateIdleLogout) {
          Spacer(modifier = Modifier.height(8.dp))
          OutlinedTextField(
            value = idleLogoutTimeoutText,
            onValueChange = { value ->
              if (value.length <= 3 && value.all { it.isDigit() }) {
                idleLogoutTimeoutText = value
                value.toIntOrNull()?.takeIf { it in 1..300 }?.let { seconds ->
                  viewModel.updateTestControls(testControls.copy(idleLogoutTimeoutSeconds = seconds))
                }
              }
            },
            label = { Text("Idle timeout (seconds)") },
            supportingText = { Text("Choose 1–300 seconds") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("chaos_idle_logout_timeout_seconds"),
            shape = RoundedCornerShape(14.dp)
          )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        TestToggleRow(
          title = "Simulate API Failure",
          subtitle = "Makes the mock payment request fail after it is recorded by the proxy.",
          checked = testControls.simulateApiFailure,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(simulateApiFailure = it)) },
          testTag = "toggle_chaos_api_failure"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        TestToggleRow(
          title = "Simulate Slow API",
          subtitle = "Adds a four-second delay before the mock API response.",
          checked = testControls.simulateSlowApi,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(simulateSlowApi = it)) },
          testTag = "toggle_chaos_slow_api"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        TestToggleRow(
          title = "Accessibility Security Block",
          subtitle = "Simulates a payment-policy rejection; app accessibility remains enabled.",
          checked = testControls.simulateAccessibilityFailure,
          onCheckedChange = {
            viewModel.updateTestControls(testControls.copy(simulateAccessibilityFailure = it))
          },
          testTag = "toggle_chaos_accessibility_failure"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        TestToggleRow(
          title = "Unsecured Wi-Fi Security Block",
          subtitle = "Simulates a security-policy rejection when the network is marked unsafe.",
          checked = testControls.simulateUnsecuredWifi,
          onCheckedChange = {
            viewModel.updateTestControls(testControls.copy(simulateUnsecuredWifi = it))
          },
          testTag = "toggle_chaos_unsecured_wifi"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        TestToggleRow(
          title = "Developer Options Security Block",
          subtitle = "Simulates a security-policy rejection when developer options are enabled.",
          checked = testControls.developerOptionsEnabled,
          onCheckedChange = {
            viewModel.updateTestControls(testControls.copy(developerOptionsEnabled = it))
          },
          testTag = "toggle_chaos_developer_options"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        // Toggle 1: Force Insufficient Balance
        TestToggleRow(
          title = "Force Insufficient Balance",
          subtitle = "Rejects all transfer and payment attempts with balance error",
          checked = testControls.forceInsufficientBalance,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(forceInsufficientBalance = it)) },
          testTag = "toggle_force_insufficient_balance"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        // Toggle 2: Force Transaction Failure
        TestToggleRow(
          title = "Force Transaction Failure",
          subtitle = "Simulates generic processor / gateway refusal",
          checked = testControls.forceFailedTransaction,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(forceFailedTransaction = it)) },
          testTag = "toggle_force_tx_failure"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        // Toggle 3: Simulate Network Timeout
        TestToggleRow(
          title = "Simulate Network Timeout",
          subtitle = "Throws deterministic 504 gateway timeout exception",
          checked = testControls.simulateNetworkError,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(simulateNetworkError = it)) },
          testTag = "toggle_simulate_network_error"
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = Color(0xFFF1F5F9))

        // Toggle 4: Force KYC Incomplete
        TestToggleRow(
          title = "Simulate Unverified KYC",
          subtitle = "Switches profile KYC status to 'Action Required'",
          checked = testControls.forceKycIncomplete,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(forceKycIncomplete = it)) },
          testTag = "toggle_force_kyc_incomplete"
        )
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Auth & Backend Controls Card
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("test_auth_seed_card"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        Text(
          "Auth & Security Controls",
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        TestToggleRow(
          title = "Mock Biometric Success",
          subtitle = "When ON, fingerprint/Face ID succeeds without hardware. When OFF, biometric auth fails.",
          checked = testControls.mockBiometricSuccess,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(mockBiometricSuccess = it)) },
          testTag = "toggle_mock_biometric"
        )
        Spacer(modifier = Modifier.height(10.dp))
        TestToggleRow(
          title = "Require Payment Auth",
          subtitle = "Force MPIN / OTP / Biometric before confirming transfers.",
          checked = testControls.requirePaymentAuth,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(requirePaymentAuth = it)) },
          testTag = "toggle_require_payment_auth"
        )
        Spacer(modifier = Modifier.height(10.dp))
        TestToggleRow(
          title = "Force OTP Always",
          subtitle = "Always show OTP dialog before payment success.",
          checked = testControls.forceOtpAlways,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(forceOtpAlways = it)) },
          testTag = "toggle_force_otp"
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
        Text(
          "Mock API & Charles Proxy",
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Payment calls send sanitized demo telemetry to the httpbin echo endpoint. Device Wi-Fi proxy settings work automatically; enable the explicit proxy to route directly through Charles.",
          fontSize = 12.sp,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
          lineHeight = 17.sp
        )
        Spacer(modifier = Modifier.height(10.dp))
        TestToggleRow(
          title = "Route through Charles Proxy",
          subtitle = "Explicit HTTP proxy; emulator host defaults to 10.0.2.2.",
          checked = testControls.useLocalProxy,
          onCheckedChange = { viewModel.updateTestControls(testControls.copy(useLocalProxy = it)) },
          testTag = "toggle_charles_proxy"
        )
        if (testControls.useLocalProxy) {
          Spacer(modifier = Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = testControls.localProxyHost,
              onValueChange = {
                viewModel.updateTestControls(testControls.copy(localProxyHost = it))
              },
              label = { Text("Charles host") },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("charles_proxy_host_input")
            )
            OutlinedTextField(
              value = testControls.localProxyPort.toString(),
              onValueChange = { value ->
                value.toIntOrNull()?.takeIf { it in 1..65535 }?.let { port ->
                  viewModel.updateTestControls(testControls.copy(localProxyPort = port))
                }
              },
              label = { Text("Port") },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              modifier = Modifier.weight(0.55f).testTag("charles_proxy_port_input")
            )
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Button(
          onClick = { viewModel.pushDatabaseSeed() },
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("push_database_seed_button"),
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(containerColor = BankBlueAccent)
        ) {
          Text("Push / Seed Database to Backend", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Comprehensive Reset Card
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("reset_demo_data_card"),
      shape = RoundedCornerShape(16.dp),
      colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
      Column(modifier = Modifier.padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Default.Refresh, contentDescription = null, tint = BankNavyPrimary)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            "Comprehensive Demo Reset",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Resets all activities: Balance ($24.5B), KYC verification flow, Credit/Debit utilization, cards, and transaction records.",
          fontSize = 12.sp,
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
          lineHeight = 16.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
          onClick = { viewModel.resetDemoData() },
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("reset_demo_data_button"),
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.buttonColors(containerColor = BankNavyDark)
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Reset Everything (Factory Demo State)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Button(
            onClick = { viewModel.resetKycOnly() },
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("reset_kyc_only_button"),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEFF6FF))
          ) {
            Text("Reset KYC Only", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = BankNavyDark)
          }

          Button(
            onClick = { viewModel.resetCreditOnly() },
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("reset_credit_only_button"),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEFF6FF))
          ) {
            Text("Reset Credit Only", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = BankNavyDark)
          }
        }
      }
    }

    if (userMessage != null) {
      Spacer(modifier = Modifier.height(14.dp))
      Surface(
        color = Color(0xFFDCFCE7),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = userMessage ?: "",
          color = Color(0xFF166534),
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(12.dp)
        )
      }
    }

    if (lastApiResponse != null) {
      Spacer(modifier = Modifier.height(14.dp))
      Surface(
        color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().testTag("mock_api_response_status")
      ) {
        Text(
          text = lastApiResponse.orEmpty(),
          color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(12.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(20.dp))
  }
}

@Composable
private fun TestToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
      )
      Text(
        subtitle,
        fontSize = 11.sp,
        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 15.sp
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = BankBlueAccent
      )
    )
  }
}
