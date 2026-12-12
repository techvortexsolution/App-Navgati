package com.vortex.pumpkhoj.ui.screens

import com.vortex.pumpkhoj.ui.theme.sdp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vortex.pumpkhoj.data.*
import com.vortex.pumpkhoj.ui.LocalNav
import com.vortex.pumpkhoj.ui.Screen
import com.vortex.pumpkhoj.ui.components.*
import com.vortex.pumpkhoj.ui.theme.LocalBrand
import kotlinx.coroutines.launch
import java.util.Calendar

enum class ToolId(val title: String, val subtitle: String, val icon: ImageVector, val c1: Long, val c2: Long) {
    TRIP("Trip cost planner", "Fuel cost & split per person", Icons.Rounded.Route, 0xFF0EA5E9, 0xFF6366F1),
    CNG("CNG vs Petrol", "Monthly savings & kit payback", Icons.Rounded.Savings, 0xFF10B981, 0xFF059669),
    EV("EV charging cost", "Cost, range added, vs petrol", Icons.Rounded.BatteryChargingFull, 0xFF3B82F6, 0xFF06B6D4),
    RANGE("Range & refuel", "How far can I go? When to refuel", Icons.Rounded.LocalGasStation, 0xFF14B8A6, 0xFF0EA5E9),
    MILEAGE("Mileage calculator", "km/L, L/100km, mpg, cost/km", Icons.Rounded.Speed, 0xFFF59E0B, 0xFFEA580C),
    CONVERT("Unit converter", "Distance, volume, efficiency, tyres", Icons.Rounded.SwapHoriz, 0xFF8B5CF6, 0xFFEC4899),
    SOS("Road SOS", "Emergency numbers & share location", Icons.Rounded.Sos, 0xFFEF4444, 0xFFF97316),
    TIPS("Eco-driving tips", "Save fuel on every trip", Icons.Rounded.Eco, 0xFF22C55E, 0xFF84CC16),
}

private val tips = listOf(
    "Keep tyres at the recommended pressure. Under-inflated tyres can cut mileage by up to 3%.",
    "Accelerate gently and anticipate traffic. Hard braking wastes the fuel you just burned.",
    "Cruise at 50–80 km/h in the highest sensible gear. Fuel use climbs sharply above 90 km/h.",
    "Switch off the engine if you'll idle for more than 60 seconds at signals or queues.",
    "Remove roof racks and extra weight. Every 50 kg costs roughly 1–2% in efficiency.",
    "Use AC wisely: at city speeds open windows are efficient, on highways AC is better.",
    "Service on time. A clogged air filter or old spark plugs quietly drain mileage.",
    "CNG cars: start on petrol in cold weather for a few seconds, then switch to CNG.",
    "CNG cylinders need a hydrotest every 3 years. Set a reminder in Garage.",
    "EVs: charge between 20–80% for daily use to keep the battery healthy longer.",
    "Plan trips to combine errands. A warm engine is far more efficient than a cold one.",
    "Fill up during cooler hours and always check the dispenser reads zero before fuelling.",
)

@Composable
fun ToolsScreen() {
    val nav = LocalNav.current
    val bottom = LocalBottomInset.current
    val tipIdx = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % tips.size
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(horizontal = 16.sdp).padding(top = 12.sdp, bottom = bottom + 16.sdp),
    ) {
        Text("Tools", style = MaterialTheme.typography.headlineMedium)
        Text("Smart calculators that work offline", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.sdp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(26.sdp)).background(LocalBrand.current.gradient).padding(20.sdp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lightbulb, null, tint = Color.White)
                Spacer(Modifier.width(8.sdp))
                Text("TIP OF THE DAY", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.9f))
            }
            Spacer(Modifier.height(8.sdp))
            Text(tips[tipIdx], style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        SectionTitle("All tools")
        ToolId.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.sdp), modifier = Modifier.padding(bottom = 12.sdp)) {
                row.forEach { t ->
                    AppCard(Modifier.weight(1f).height(150.sdp), onClick = { nav.push(Screen.Tool(t)) }) {
                        GradientIcon(t.icon, 46.sdp, Brush.linearGradient(listOf(Color(t.c1), Color(t.c2))))
                        Spacer(Modifier.weight(1f))
                        Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(t.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ToolScreen(id: ToolId, onBack: () -> Unit) {
    SubScreen(id.title, onBack) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.sdp)
                .navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.sdp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.sdp)) {
                GradientIcon(id.icon, 40.sdp, Brush.linearGradient(listOf(Color(id.c1), Color(id.c2))))
                Spacer(Modifier.width(12.sdp))
                Text(id.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when (id) {
                ToolId.TRIP -> TripTool()
                ToolId.CNG -> CngTool()
                ToolId.EV -> EvTool()
                ToolId.MILEAGE -> MileageTool()
                ToolId.RANGE -> RangeTool()
                ToolId.CONVERT -> ConverterTool()
                ToolId.SOS -> SosTool()
                ToolId.TIPS -> tips.forEachIndexed { i, t ->
                    AppCard(Modifier.fillMaxWidth()) {
                        Row {
                            Text("${i + 1}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(36.sdp))
                            Text(t, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.sdp))
        }
    }
}

@Composable
private fun Results(content: @Composable ColumnScope.() -> Unit) {
    AppCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), content = content)
}

private fun activeEfficiency(): Double? {
    val v = AppStore.activeVehicle ?: return null
    return computeStats(AppStore.logs.filter { it.vehicleId == v.id }).avgEfficiency
}

@Composable
private fun TripTool() {
    val cur = AppStore.settings.currency
    val d = AppStore.settings.distUnit
    val fuel = AppStore.activeVehicle?.fuel ?: FuelType.PETROL
    var dist by remember { mutableStateOf("120") }
    var eff by remember { mutableStateOf(plain(activeEfficiency(), 1).ifBlank { "15" }) }
    var price by remember { mutableStateOf(plain(AppStore.logs.firstOrNull { it.fuel == fuel }?.price).ifBlank { "105" }) }
    var people by remember { mutableStateOf("1") }
    var extra by remember { mutableStateOf("") }
    var round by remember { mutableStateOf(false) }

    NumField("Distance (one way)", dist, { dist = it }, suffix = d)
    Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
        NumField("Efficiency", eff, { eff = it }, Modifier.weight(1f), suffix = "$d/${fuel.unit}")
        NumField("Price", price, { price = it }, Modifier.weight(1f), prefix = cur)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
        NumField("Tolls & parking", extra, { extra = it }, Modifier.weight(1f), prefix = cur)
        NumField("People", people, { people = it }, Modifier.weight(1f), decimal = false)
    }
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Round trip", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Switch(round, { round = it })
        }
    }
    val total = dist.dbl() * if (round) 2 else 1
    val fuelNeeded = if (eff.dbl() > 0) total / eff.dbl() else 0.0
    val fuelCost = fuelNeeded * price.dbl()
    val all = fuelCost + extra.dbl()
    val per = all / (people.dbl().coerceAtLeast(1.0))
    Results {
        ResultRow("Total distance", "${num(total, 0)} $d")
        ResultRow("Fuel needed", "${num(fuelNeeded, 2)} ${fuel.unit}")
        ResultRow("Fuel cost", money(fuelCost))
        ResultRow("Trip total", money(all), highlight = true)
        if (people.dbl() > 1) ResultRow("Per person", money(per), highlight = true)
    }
}

@Composable
private fun CngTool() {
    val cur = AppStore.settings.currency
    var km by remember { mutableStateOf("1500") }
    var pPrice by remember { mutableStateOf("105") }
    var pEff by remember { mutableStateOf("15") }
    var cPrice by remember { mutableStateOf("80") }
    var cEff by remember { mutableStateOf("24") }
    var kit by remember { mutableStateOf("65000") }
    NumField("Monthly driving", km, { km = it }, suffix = "km")
    Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
        NumField("Petrol price", pPrice, { pPrice = it }, Modifier.weight(1f), prefix = cur, suffix = "/L")
        NumField("Petrol mileage", pEff, { pEff = it }, Modifier.weight(1f), suffix = "km/L")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
        NumField("CNG price", cPrice, { cPrice = it }, Modifier.weight(1f), prefix = cur, suffix = "/kg")
        NumField("CNG mileage", cEff, { cEff = it }, Modifier.weight(1f), suffix = "km/kg")
    }
    NumField("CNG kit cost (0 if factory-fitted)", kit, { kit = it }, prefix = cur)
    val petrol = if (pEff.dbl() > 0) km.dbl() / pEff.dbl() * pPrice.dbl() else 0.0
    val cng = if (cEff.dbl() > 0) km.dbl() / cEff.dbl() * cPrice.dbl() else 0.0
    val save = petrol - cng
    Results {
        ResultRow("Petrol / month", money(petrol))
        ResultRow("CNG / month", money(cng))
        ResultRow("You save / month", money(save), highlight = true)
        ResultRow("You save / year", money(save * 12), highlight = true)
        ResultRow(
            "Kit payback",
            when {
                kit.dbl() <= 0 -> "Instant"
                save <= 0 -> "Never at these prices"
                else -> "${num(kit.dbl() / save, 1)} months"
            },
        )
        if (petrol > 0) ResultRow("Running cost cut", "${num(save / petrol * 100, 0)}%")
    }
}

@Composable
private fun EvTool() {
    val cur = AppStore.settings.currency
    var battery by remember { mutableStateOf("30") }
    var from by remember { mutableFloatStateOf(20f) }
    var to by remember { mutableFloatStateOf(80f) }
    var tariff by remember { mutableStateOf("8") }
    var eff by remember { mutableStateOf("7") }
    var loss by remember { mutableStateOf("10") }
    var petrolPrice by remember { mutableStateOf("105") }
    var petrolEff by remember { mutableStateOf("15") }
    NumField("Battery capacity", battery, { battery = it }, suffix = "kWh")
    AppCard(Modifier.fillMaxWidth()) {
        Text("Charge from ${from.toInt()}% to ${to.toInt()}%", style = MaterialTheme.typography.titleSmall)
        RangeSlider(
            value = from..to, onValueChange = { r -> from = r.start; to = r.endInclusive },
            valueRange = 0f..100f, steps = 19,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
        NumField("Tariff", tariff, { tariff = it }, Modifier.weight(1f), prefix = cur, suffix = "/kWh")
        NumField("Efficiency", eff, { eff = it }, Modifier.weight(1f), suffix = "km/kWh")
    }
    NumField("Charging losses", loss, { loss = it }, suffix = "%")
    Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
        NumField("Petrol price", petrolPrice, { petrolPrice = it }, Modifier.weight(1f), prefix = cur)
        NumField("Petrol mileage", petrolEff, { petrolEff = it }, Modifier.weight(1f), suffix = "km/L")
    }
    val energy = battery.dbl() * (to - from) / 100.0
    val grid = energy / (1 - (loss.dbl() / 100.0).coerceIn(0.0, 0.5))
    val cost = grid * tariff.dbl()
    val range = energy * eff.dbl()
    val perKm = if (range > 0) cost / range else 0.0
    val petrolPerKm = if (petrolEff.dbl() > 0) petrolPrice.dbl() / petrolEff.dbl() else 0.0
    Results {
        ResultRow("Energy into battery", "${num(energy, 1)} kWh")
        ResultRow("Energy from grid", "${num(grid, 1)} kWh")
        ResultRow("Charging cost", money(cost, 0), highlight = true)
        ResultRow("Range added", "${num(range, 0)} km", highlight = true)
        ResultRow("EV cost / km", money(perKm, 2))
        ResultRow("Petrol cost / km", money(petrolPerKm, 2))
        if (petrolPerKm > 0 && range > 0) ResultRow("Saved vs petrol", money(range * petrolPerKm - cost))
    }
}

@Composable
private fun RangeTool() {
    val v = AppStore.activeVehicle
    val fuel = v?.fuel ?: FuelType.PETROL
    val d = AppStore.settings.distUnit
    var tank by remember { mutableStateOf(plain(v?.tankCapacity, 1).ifBlank { if (fuel == FuelType.EV) "30" else "35" }) }
    var eff by remember { mutableStateOf(plain(activeEfficiency(), 1).ifBlank { if (fuel == FuelType.EV) "7" else "15" }) }
    var price by remember { mutableStateOf(plain(AppStore.logs.firstOrNull { it.fuel == fuel }?.price).ifBlank { if (fuel == FuelType.EV) "12" else "105" }) }
    var level by remember { mutableFloatStateOf(0.35f) }
    if (v != null) {
        Text("Using ${v.name} · ${fuel.label}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    NumField(if (fuel == FuelType.EV) "Battery capacity" else "Tank capacity", tank, { tank = it }, suffix = fuel.unit)
    NumField("Your mileage", eff, { eff = it }, suffix = "$d/${fuel.unit}")
    NumField("Price", price, { price = it }, prefix = AppStore.settings.currency, suffix = "/${fuel.unit}")
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (fuel == FuelType.EV) "Battery now" else "Fuel gauge now", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${(level * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(level, { level = it }, valueRange = 0f..1f, steps = 19)
    }
    val cap = tank.dbl(); val e = eff.dbl(); val p = price.dbl()
    Results {
        if (cap > 0 && e > 0) {
            val left = cap * level
            val range = left * e
            val reserve = cap * 0.12 * e
            ResultRow("Range left", "${num(range, 0)} $d", highlight = true)
            ResultRow("Refuel within", if (range > reserve) "${num(range - reserve, 0)} $d" else "Now: you're on reserve", highlight = range <= reserve)
            ResultRow("Full ${if (fuel == FuelType.EV) "charge" else "tank"} range", "${num(cap * e, 0)} $d")
            ResultRow("To fill up", "${num(cap - left, 1)} ${fuel.unit}")
            if (p > 0) ResultRow("Cost to fill", money((cap - left) * p), highlight = true)
        } else {
            Text("Enter capacity and mileage to see your range.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MileageTool() {
    var dist by remember { mutableStateOf("") }
    var fuel by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    NumField("Distance driven", dist, { dist = it }, suffix = "km")
    NumField("Fuel used", fuel, { fuel = it }, suffix = "L / kg")
    NumField("Amount spent (optional)", cost, { cost = it }, prefix = AppStore.settings.currency)
    val d = dist.dbl()
    val f = fuel.dbl()
    Results {
        if (d > 0 && f > 0) {
            ResultRow("Mileage", "${num(d / f, 2)} km/L", highlight = true)
            ResultRow("Consumption", "${num(f / d * 100, 2)} L/100km")
            ResultRow("US mpg", num(d / f * 2.35215, 1))
            ResultRow("UK mpg", num(d / f * 2.82481, 1))
            if (cost.dbl() > 0) ResultRow("Cost per km", money(cost.dbl() / d, 2), highlight = true)
        } else {
            Text("Enter distance and fuel used to see results.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ConverterTool() {
    val cats = listOf("Distance", "Volume", "Efficiency", "Pressure")
    var cat by remember { mutableStateOf(cats[0]) }
    var value by remember { mutableStateOf("1") }
    ChoiceChips(cats, cat, { it }, { cat = it })
    NumField("Value", value, { value = it })
    val v = value.dbl()
    Results {
        when (cat) {
            "Distance" -> {
                ResultRow("$value km →", "${num(v * 0.621371, 3)} mi")
                ResultRow("$value mi →", "${num(v * 1.609344, 3)} km")
                ResultRow("$value m →", "${num(v * 3.28084, 2)} ft")
            }
            "Volume" -> {
                ResultRow("$value L →", "${num(v * 0.264172, 3)} US gal")
                ResultRow("$value L →", "${num(v * 0.219969, 3)} UK gal")
                ResultRow("$value US gal →", "${num(v * 3.78541, 3)} L")
            }
            "Efficiency" -> {
                ResultRow("$value km/L →", if (v > 0) "${num(100 / v, 2)} L/100km" else "-")
                ResultRow("$value km/L →", "${num(v * 2.35215, 2)} US mpg")
                ResultRow("$value L/100km →", if (v > 0) "${num(100 / v, 2)} km/L" else "-")
                ResultRow("$value US mpg →", "${num(v * 0.425144, 2)} km/L")
            }
            else -> {
                ResultRow("$value psi →", "${num(v * 0.0689476, 3)} bar")
                ResultRow("$value bar →", "${num(v * 14.5038, 2)} psi")
                ResultRow("$value psi →", "${num(v * 6.89476, 1)} kPa")
            }
        }
    }
}

@Composable
private fun SosTool() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    val numbers = listOf(
        Triple("112", "National emergency", Icons.Rounded.Emergency),
        Triple("108", "Ambulance", Icons.Rounded.LocalHospital),
        Triple("1033", "NHAI highway helpline", Icons.Rounded.AddRoad),
        Triple("101", "Fire", Icons.Rounded.LocalFireDepartment),
        Triple("1073", "Road accident helpline", Icons.Rounded.CarCrash),
    )
    Text("India helplines. Tap to open the dialer.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    numbers.forEach { (n, label, icon) ->
        AppCard(Modifier.fillMaxWidth(), onClick = { Launch.dial(ctx, n) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TintIcon(icon, Color(0xFFEF4444))
                Spacer(Modifier.width(14.sdp))
                Column(Modifier.weight(1f)) {
                    Text(n, style = MaterialTheme.typography.titleLarge)
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.Call, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
    fun toast(msg: String) = android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
    fun shareNow() {
        sharing = true
        scope.launch {
            val r = LocationHelper.locate(ctx)
            sharing = false
            when (r) {
                is LocationResult.Found -> Launch.shareText(
                    ctx, "I need help. My location: https://maps.google.com/?q=${r.location.latitude},${r.location.longitude}", "Share location",
                )
                LocationResult.Disabled -> {
                    toast("Turn on Location, then tap Share again.")
                    ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                LocationResult.NoPermission -> toast("Allow location access to share where you are.")
                LocationResult.Unavailable -> toast("Couldn't get a location fix. Try near a window or outdoors.")
            }
        }
    }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted -> if (granted.values.any { it }) shareNow() else toast("Allow location access to share where you are.") }
    Button(
        onClick = {
            if (LocationHelper.hasPermission(ctx)) shareNow()
            else permission.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION))
        },
        modifier = Modifier.fillMaxWidth().height(56.sdp), shape = RoundedCornerShape(18.sdp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444), contentColor = Color.White),
    ) {
        if (sharing) CircularProgressIndicator(Modifier.size(20.sdp), color = Color.White, strokeWidth = 2.sdp)
        else Icon(Icons.Rounded.ShareLocation, null)
        Spacer(Modifier.width(8.sdp))
        Text("Share my live location", fontWeight = FontWeight.Bold)
    }
}
