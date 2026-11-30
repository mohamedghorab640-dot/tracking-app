package com.mohamed.tracking.ui

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mohamed.tracking.location.LatLng
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Theme {
                TrackingScreen()
            }
        }
    }
}

private fun formatDateTime(timeMillis: Long): String {
    return try {
        SimpleDateFormat("yyyy/MM/dd - HH:mm", Locale.getDefault()).format(Date(timeMillis))
    } catch (_: Exception) {
        ""
    }
}

@Composable
fun TrackingScreen(viewModel: TrackingViewModel = viewModel()) {
    val context = LocalContext.current
    val isSharing by viewModel.isSharing.collectAsState()
    val location by viewModel.currentLocation.collectAsState()
    val address by viewModel.address.collectAsState()
    val lastUpdate by viewModel.lastUpdateTime.collectAsState()
    val people by viewModel.people.collectAsState()
    val history by viewModel.history.collectAsState()

    var permissionGranted by remember { mutableStateOf(viewModel.hasLocationPermission()) }
    var introSeen by remember { mutableStateOf(viewModel.introSeen) }
    var newPersonName by remember { mutableStateOf("") }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionGranted = viewModel.hasLocationPermission()
        if (permissionGranted) {
            viewModel.startPreview()
        } else {
            Toast.makeText(context, "من غير إذن الموقع التطبيق مش هيعرف يحدد مكانك", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        permissionGranted = viewModel.hasLocationPermission()
        if (permissionGranted) viewModel.startPreview()
    }

    fun requestPermissions() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("تتبع", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "مشاركة موقعك مع عيلتك وأصحابك — بموافقتك أنت، وبموافقتهم هم.",
            fontSize = 14.sp
        )

        // ---- Consent intro ----
        if (!introSeen) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("مهم — اقرأ قبل ما تبدأ", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "• التطبيق ده بيشارك موقعك أنت بس، ولما أنت تدوس \"ابدأ المشاركة\" بس.\n" +
                            "• مفيش حد بيتم تتبعه من غير ما ينزّل التطبيق بنفسه ويوافق على مشاركة موقعه.\n" +
                            "• لما تدوس \"إيقاف المشاركة\" المشاركة بتقف فورًا.\n" +
                            "• موقعك وسجل أماكنك محفوظين على تليفونك بس، ومش بيتبعتوا لأي سيرفر في النسخة دي."
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = {
                        viewModel.dismissIntro()
                        introSeen = true
                    }) { Text("فهمت، ابدأ") }
                }
            }
        }

        // ---- Permission card ----
        if (!permissionGranted) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("التطبيق محتاج إذن الموقع", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "عشان يوريك مكانك على الخريطة ويشاركه لما أنت تختار كده. " +
                            "اختار \"أثناء استخدام التطبيق\" لما يطلع لك السؤال."
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { requestPermissions() }) {
                        Text("السماح بالوصول للموقع")
                    }
                }
            }
        }

        // ---- Status card ----
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isSharing) Color(0xFFE8F5E9) else Color(0xFFF5F5F5)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    if (isSharing) "● مشاركة مفعّلة" else "○ مشاركة متوقفة",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSharing) Color(0xFF2E7D32) else Color(0xFF616161)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("خط العرض: ${location?.latitude ?: "—"}")
                Text("خط الطول: ${location?.longitude ?: "—"}")
                if (!address.isNullOrBlank()) Text("العنوان التقريبي: $address")
                if (lastUpdate != null) Text("آخر تحديث: ${formatDateTime(lastUpdate!!)}")
                if (location == null && permissionGranted) {
                    Text("جارٍ تحديد موقعك… تأكد إن الـ GPS شغال وأنت في مكان مفتوح أو قريب من الشبكة.")
                }
            }
        }

        // ---- Map (OpenStreetMap / osmdroid, no API key) ----
        if (permissionGranted) {
            OsmMap(location = location, modifier = Modifier.fillMaxWidth().height(320.dp))
        } else {
            Card(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("الخريطة هتظهر هنا بعد ما تسمح بالوصول للموقع.")
                }
            }
        }

        // ---- Start / stop + share ----
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isSharing) {
                Button(
                    onClick = { viewModel.stopSharing() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                    modifier = Modifier.weight(1f)
                ) { Text("إيقاف المشاركة") }
            } else {
                Button(
                    onClick = {
                        if (!permissionGranted) {
                            requestPermissions()
                        } else {
                            viewModel.startSharing()
                            Toast.makeText(context, "المشاركة اشتغلت", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("ابدأ المشاركة") }
            }
            Button(
                onClick = {
                    val ok = viewModel.shareMyLocation()
                    if (!ok) {
                        Toast.makeText(context, "لسه موقعك مش متحدد، استنى ثواني وحاول تاني", Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.weight(1f)
            ) { Text("مشاركة موقعي") }
        }
        Text(
            "زرار \"مشاركة موقعي\" بيبعت رابط خرائط جوجل بمكانك الحالي على واتساب أو أي تطبيق — " +
                "ابعت الرابط بس للي متفقين معاك على كده.",
            fontSize = 13.sp
        )

        // ---- My circle ----
        Text("دائرتي — الناس اللي ببعت لهم موقعي", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            TextField(
                value = newPersonName,
                onValueChange = { newPersonName = it },
                label = { Text("اسم الشخص") },
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                viewModel.addPerson(newPersonName)
                newPersonName = ""
            }) { Text("إضافة") }
        }
        if (people.isEmpty()) {
            Text("لسه مفيش حد في دائرتك. ضيف اسم حد من عيلتك أو أصحابك.", fontSize = 14.sp)
        } else {
            for (person in people) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(person.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                val ok = viewModel.shareMyLocation(person.name)
                                if (!ok) {
                                    Toast.makeText(
                                        context,
                                        "لسه موقعك مش متحدد، استنى ثواني وحاول تاني",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }) { Text("شارك معه") }
                            OutlinedButton(onClick = { viewModel.deletePerson(person) }) {
                                Text("حذف")
                            }
                        }
                    }
                }
            }
        }

        // ---- Location history ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("سجل الأماكن (على تليفونك بس)", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { viewModel.clearHistory() }) { Text("مسح السجل") }
        }
        if (history.isEmpty()) {
            Text("لسه مفيش أماكن مسجلة. السجل بيتسجل وأنت مشغّل المشاركة.", fontSize = 14.sp)
        } else {
            for (point in history.take(50)) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(formatDateTime(point.timestamp), fontWeight = FontWeight.Bold)
                        Text("${point.latitude}، ${point.longitude}")
                        if (!point.address.isNullOrBlank()) Text(point.address!!, fontSize = 13.sp)
                    }
                }
            }
        }

        Text(
            "النسخة الأولى: موقعك أنت + رابط مشاركة. التتبع المباشر لحظة بلحظة بين تليفونين " +
                "هيحتاج خطوة لاحقة (مشروع Firebase مجاني) — شوف ملف README في المشروع.",
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/** OpenStreetMap view (osmdroid). No Google Maps API key is needed. */
@Composable
fun OsmMap(location: LatLng?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val markerHolder = remember { mutableStateOf<Marker?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            Configuration.getInstance().load(
                ctx,
                ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
            )
            Configuration.getInstance().userAgentValue = ctx.packageName
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                controller.setZoom(16.0)
                // Default centre: Cairo, until the real location arrives.
                controller.setCenter(GeoPoint(30.0444, 31.2357))
                val marker = Marker(this)
                marker.title = "موقعي الحالي"
                marker.position = GeoPoint(30.0444, 31.2357)
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                markerHolder.value = marker
                overlays.add(marker)
                onResume()
            }
        },
        update = { map ->
            location?.let {
                val point = GeoPoint(it.latitude, it.longitude)
                map.controller.animateTo(point)
                markerHolder.value?.position = point
                map.invalidate()
            }
        },
        onRelease = { map ->
            map.onPause()
            map.onDetach()
        }
    )
}
