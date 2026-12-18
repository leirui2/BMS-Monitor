package de.drick.bmsmonitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.drick.bmsmonitor.R
import de.drick.bmsmonitor.bluetooth.BluetoothLeConnectionService
import de.drick.bmsmonitor.bms_adapter.BmsInfo
import de.drick.bmsmonitor.bms_adapter.GeneralCellInfo
import de.drick.bmsmonitor.bms_adapter.GeneralDeviceInfo
import de.drick.bmsmonitor.bms_adapter.MonitorService

@Composable
private fun localizedBalanceState(raw: String): String {
    val match = remember(raw) {
        Regex("^(Off|On|Charging|Discharging|Balancing)(?: (.+))?$").matchEntire(raw)
    } ?: return raw
    val stateRes = when (match.groupValues[1]) {
        "Off" -> R.string.state_off
        "On" -> R.string.state_on
        "Charging" -> R.string.balance_state_charging
        "Discharging" -> R.string.balance_state_discharging
        "Balancing" -> R.string.balance_state_balancing
        else -> null
    }
    val state = if (stateRes != null) stringResource(stateRes) else match.groupValues[1]
    val rest = match.groupValues[2]
    return if (rest.isBlank()) state else "$state $rest"
}

private fun bmsErrorResource(raw: String): Int? = when (raw) {
    "Charge over temperature" -> R.string.bms_error_charge_over_temp
    "Charge under temperature" -> R.string.bms_error_charge_under_temp
    "CPU AUX Anomaly" -> R.string.bms_error_cpu_aux_anomaly
    "Cell under voltage" -> R.string.bms_error_cell_under_voltage
    "Error 0x00 0x10" -> R.string.bms_error_0x0010
    "Error 0x00 0x20" -> R.string.bms_error_0x0020
    "Error 0x00 0x40" -> R.string.bms_error_0x0040
    "Error 0x00 0x80" -> R.string.bms_error_0x0080
    "Sample-wire resistance too large" -> R.string.bms_error_sample_wire_resistance
    "Error 0x02 0x00" -> R.string.bms_error_0x0200
    "Cell count is not equal to settings" -> R.string.bms_error_cell_count
    "Current sensor anomaly" -> R.string.bms_error_current_sensor_anomaly
    "Cell over voltage" -> R.string.bms_error_cell_over_voltage
    "Error 0x20 0x00" -> R.string.bms_error_0x2000
    "Charge over current protection" -> R.string.bms_error_charge_over_current
    "Error 0x80 0x00" -> R.string.bms_error_0x8000
    else -> null
}

@Composable
private fun localizedBmsErrors(errors: List<String>): String {
    val localized = mutableListOf<String>()
    for (error in errors) {
        val resId = bmsErrorResource(error)
        localized += if (resId != null) stringResource(resId) else error
    }
    return localized.joinToString(", ")
}

@Composable
fun BatteryDetailScreen(
    deviceAddress: String,
    isMarked: Boolean,
    isRecording: Boolean,
    onAction: (MainUIAction) -> Unit
) {
    val ctx = LocalContext.current
    val bmsInfoFlow = remember(deviceAddress) {
        MonitorService.getBmsMonitor(ctx, deviceAddress)
    }
    val bmsInfo by bmsInfoFlow.collectAsStateWithLifecycle(BmsInfo(BluetoothLeConnectionService.State.Disconnected, null))
    BatteryViewNullable(
        connectionState = bmsInfo.state,
        cellInfo = bmsInfo.cellInfo,
        isMarked = isMarked,
        isRecording = isRecording,
        onMarkToggle = {
            if (isMarked) {
                onAction(MainUIAction.UnMarkDevice(deviceAddress))
            } else {
                bmsInfo.cellInfo?.deviceInfo?.let {
                    onAction(MainUIAction.MarkDevice(deviceAddress, it))
                }
            }
        },
        onRecordingToggle = { mode ->
            onAction(MainUIAction.ToggleRecording(deviceAddress, mode))
        }
    )
}

@Composable
fun BatteryViewNullable(
    connectionState: BluetoothLeConnectionService.State,
    cellInfo: GeneralCellInfo?,
    isMarked: Boolean,
    isRecording: Boolean,
    onMarkToggle: () -> Unit,
    onRecordingToggle: (BatteryViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    if (cellInfo != null) {
        var mode by remember { mutableStateOf(BatteryViewMode.Detail) }
        Column {
            when (mode) {
                BatteryViewMode.Detail -> BatteryView(
                    modifier = modifier.weight(1f),
                    cellInfo = cellInfo,
                )
                BatteryViewMode.Vehicle -> VehicleScreen(
                    modifier = modifier.weight(1f),
                    batteryInfo = cellInfo,
                )
            }
            BatteryButtonBar(
                modifier = Modifier,
                isMarked = isMarked,
                isRecording = isRecording,
                mode = mode,
                onMarkToggle = onMarkToggle,
                onRecordingToggle = { onRecordingToggle(mode) },
                onModeToggle = {
                    mode = when (mode) {
                        BatteryViewMode.Detail -> BatteryViewMode.Vehicle
                        BatteryViewMode.Vehicle -> BatteryViewMode.Detail
                    }
                }
            )
        }
    } else {
        Column(modifier) {
            val connectionText = when (connectionState) {
                BluetoothLeConnectionService.State.Connected -> stringResource(R.string.connection_state_connected)
                BluetoothLeConnectionService.State.Connecting -> stringResource(R.string.connection_state_connecting)
                BluetoothLeConnectionService.State.Disconnecting -> stringResource(R.string.connection_state_disconnecting)
                BluetoothLeConnectionService.State.Disconnected -> stringResource(R.string.connection_state_disconnected)
            }
            Text(stringResource(R.string.connection_state_label, connectionText))
            Text(stringResource(R.string.no_values_received))
        }
    }
}

enum class BatteryViewMode {
    Detail, Vehicle
}

@Composable
fun BatteryButtonBar(
    isMarked: Boolean,
    isRecording: Boolean,
    mode: BatteryViewMode,
    onMarkToggle: () -> Unit,
    onRecordingToggle: () -> Unit,
    onModeToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier) {
        Spacer(Modifier.weight(.5f))
        Button(
            modifier = Modifier,
            onClick = onRecordingToggle
        ) {
            val text = if (isRecording) {
                stringResource(R.string.stop_recording)
            } else {
                stringResource(R.string.start_recording)
            }
            Text(text)
        }
        Spacer(Modifier.weight(1f))
        Button(
            modifier = Modifier,
            onClick = onMarkToggle
        ) {
            val icon = if (isMarked) Icons.Default.Star else Icons.Default.StarOutline
            Icon(
                imageVector = icon,
                contentDescription = stringResource(R.string.mark_unmark_device)
            )
        }
        Spacer(Modifier.weight(1f))
        Button(
            modifier = Modifier,
            onClick = onModeToggle
        ) {
            val icon = when (mode) {
                BatteryViewMode.Detail -> Icons.Default.TwoWheeler
                BatteryViewMode.Vehicle -> Icons.Default.BatteryStd
            }
            Icon(
                imageVector = icon,
                contentDescription = stringResource(R.string.mode_switch)
            )
        }
        Spacer(Modifier.weight(.5f))
    }
}


@Preview(showBackground = true, device = "spec:parent=pixel_5")
@Composable
private fun BatteryInfoPreview() {
    val mock = GeneralCellInfo(
        deviceInfo = GeneralDeviceInfo("Test name", "Long test name"),
        stateOfCharge = 69,
        maxCapacity = 28f,
        current = 2.2f,
        cellVoltages = floatArrayOf(
            3.85f,
            3.89f,
            4.01f,
            4.15f,
            4.03f,
            3.69f
        ),
        cellMinIndex = 5,
        cellMaxIndex = 3,
        cellDelta = 0.46f,
        cellBalance = booleanArrayOf(
            false,
            true,
            false,
            false,
            false,
            true
        ),
        balanceState = "Balancing",
        errorList = listOf("Under voltage protection"),
        chargingEnabled = true,
        dischargingEnabled = false,
        temp0 = 19.5f,
        temp1 = 21.1f,
        tempMos = 35.81f
    )
    BatteryView(
        modifier = Modifier.fillMaxSize(),
        cellInfo = mock
    )
}



@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BatteryView(
    cellInfo: GeneralCellInfo,
    modifier: Modifier = Modifier
) {
    val voltageText = remember(cellInfo) {
        val voltage = cellInfo.cellVoltages.sum()
        "%.2f".format(voltage)
    }
    val deviceInfo = cellInfo.deviceInfo

    Column(
        modifier
            .padding(8.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Box(Modifier.fillMaxWidth()) {
            Text(
                modifier = Modifier.align(Alignment.Center),
                text = deviceInfo?.name ?: stringResource(R.string.unknown_device),
                style = MaterialTheme.typography.headlineLarge
            )
        }
        Text(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            text = deviceInfo?.longName ?: stringResource(R.string.unknown_device),
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                text = "${voltageText}V",
                style = MaterialTheme.typography.displayLarge
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "%.2fA".format(cellInfo.current),
                style = MaterialTheme.typography.displayLarge
            )
            Spacer(Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.battery_soc, cellInfo.stateOfCharge),
                style = MaterialTheme.typography.displaySmall
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.battery_capacity, cellInfo.maxCapacity),
                style = MaterialTheme.typography.displaySmall
            )
            Spacer(Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chargingText = if (cellInfo.chargingEnabled) {
                stringResource(R.string.state_on)
            } else {
                stringResource(R.string.state_off)
            }
            Text(
                text = stringResource(R.string.battery_charging, chargingText),
                style = MaterialTheme.typography.bodyLarge
            )
            val dischargingText = if (cellInfo.dischargingEnabled) {
                stringResource(R.string.state_on)
            } else {
                stringResource(R.string.state_off)
            }
            Text(
                text = stringResource(R.string.battery_discharging, dischargingText),
                style = MaterialTheme.typography.bodyLarge
            )
        }
        if (cellInfo.errorList.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            val errorMessage = localizedBmsErrors(cellInfo.errorList)
            Text(
                modifier = Modifier.align(Alignment.CenterHorizontally),
                text = errorMessage,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(
                    R.string.battery_temperatures,
                    cellInfo.temp0,
                    cellInfo.temp1,
                    cellInfo.tempMos
                )
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            text = stringResource(R.string.cell_voltages),
            style = MaterialTheme.typography.titleMedium
        )
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = stringResource(R.string.cell_min_desc)
                )
                val cellMinIndex = cellInfo.cellMinIndex
                val cellMinVoltage = cellInfo.cellVoltages[cellMinIndex]
                Text("(%d) %.3f".format(cellMinIndex + 1, cellMinVoltage))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = stringResource(R.string.cell_max_desc)
                )
                val cellMaxIndex = cellInfo.cellMaxIndex
                val cellMaxVoltage = cellInfo.cellVoltages[cellMaxIndex]
                Text("(%d) %.3f".format(cellMaxIndex + 1, cellMaxVoltage))
            }
            Text("Δ %.0f mV".format(cellInfo.cellDelta * 1000f))
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.balancer_label,
                    localizedBalanceState(cellInfo.balanceState)
                )
            )
        }

        Spacer(Modifier.height(12.dp))
        FlowRow(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            cellInfo.cellVoltages.forEachIndexed { index, voltage ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        text = "%02d".format(index + 1)
                    )
                    Spacer(Modifier.width(8.dp))
                    val color = when (index) {
                        cellInfo.cellMinIndex -> MaterialTheme.colorScheme.inversePrimary
                        cellInfo.cellMaxIndex -> MaterialTheme.colorScheme.primary
                        else -> LocalContentColor.current
                    }
                    val textModifier = if (cellInfo.cellBalance[index]) {
                        Modifier
                            .background(MaterialTheme.colorScheme.secondary)
                            .padding(4.dp)
                    } else {
                        Modifier.padding(4.dp)
                    }
                    Text(
                        modifier = textModifier,
                        text = "%.3f".format(voltage),
                        color = color
                    )
                }
            }
        }
        Spacer(Modifier.height(60.dp))
    }

}

@Preview(showBackground = true)
@Composable
private fun PreviewBatteryWidget() {
    val mock = GeneralCellInfo(
        deviceInfo = GeneralDeviceInfo("Test name", "Long test name"),
        stateOfCharge = 69,
        maxCapacity = 28f,
        current = 2.2f,
        cellVoltages = floatArrayOf(
            3.85f,
            3.89f,
            4.01f,
            4.15f,
            4.03f,
            3.69f
        ),
        cellMinIndex = 5,
        cellMaxIndex = 3,
        cellDelta = 0.46f,
        cellBalance = booleanArrayOf(
            false,
            true,
            false,
            false,
            false,
            true
        ),
        balanceState = "Discharge",
        errorList = emptyList(),
        chargingEnabled = true,
        dischargingEnabled = true,
        temp0 = 19.5f,
        temp1 = 21.1f,
        tempMos = 35.81f
    )
    BatteryWidget(batteryInfo = mock)
}

@Composable
fun BatteryWidget(
    batteryInfo: GeneralCellInfo,
    modifier: Modifier = Modifier
) {
    val voltageText = remember(batteryInfo) {
        val voltage = batteryInfo.cellVoltages.sum()
        "%.2f".format(voltage)
    }
    Column(
        modifier = modifier.padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                text = "${voltageText}V",
                style = MaterialTheme.typography.displayMedium
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "%.1fA".format(batteryInfo.current),
                style = MaterialTheme.typography.displayMedium
            )
            Spacer(Modifier.weight(1f))
        }
        Text(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            text = stringResource(R.string.battery_soc, batteryInfo.stateOfCharge),
            style = MaterialTheme.typography.displaySmall
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = stringResource(R.string.cell_min_desc)
                )
                val cellMinIndex = batteryInfo.cellMinIndex
                val cellMinVoltage = batteryInfo.cellVoltages[cellMinIndex]
                Text("(%d) %.3f".format(cellMinIndex + 1, cellMinVoltage))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    modifier = Modifier.size(18.dp),
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = stringResource(R.string.cell_max_desc)
                )
                val cellMaxIndex = batteryInfo.cellMaxIndex
                val cellMaxVoltage = batteryInfo.cellVoltages[cellMaxIndex]
                Text("(%d) %.3f".format(cellMaxIndex + 1, cellMaxVoltage))
            }
            Text("Δ %.0f mV".format( batteryInfo.cellDelta * 1000f))
        }
        Spacer(Modifier.height(12.dp))
    }
}
