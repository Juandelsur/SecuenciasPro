/*
 * ======================================================================================
 * PROYECTO: Control de Secuencias LED vía Bluetooth LE (BLE)
 * AUTORES: Matías Arias, Juan Muñoz
 * PLATAFORMA: Android (Kotlin + Jetpack Compose)
 * HARDWARE OBJETIVO: Módulo HM-10 / AT-09 + Arduino Uno
 *
 * DESCRIPCIÓN:
 * Esta actividad gestiona el ciclo completo de la comunicación BLE:
 * 1. Autenticación de usuario (Login simulado).
 * 2. Gestión de permisos en tiempo de ejecución (Android 12 vs Legacy).
 * 3. Escaneo de dispositivos BLE cercanos.
 * 4. Conexión GATT (Generic Attribute Profile) y descubrimiento de servicios.
 * 5. Envío de comandos de control ('0', '1', '2', '3') a la característica de escritura.
 * ======================================================================================
 */

package com.example.secuenciaspro

// Importaciones del Framework Android y Jetpack Compose
import android.Manifest
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import java.util.*

/**
 * MainActivity: Punto de entrada de la aplicación.
 * Hereda de ComponentActivity para soportar el moderno toolkit de UI Jetpack Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configuramos el contenido visual usando funciones Composable
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    // Iniciamos el flujo de navegación de la App
                    AppNavigation()
                }
            }
        }
    }
}

// ============================================================================================
// CONSTANTES Y VARIABLES GLOBALES (SINGLETON DE COMUNICACIÓN)
// ============================================================================================

/*
 * UUIDs (Identificadores Únicos Universales):
 * Estos valores son específicos del fabricante para módulos seriales BLE (HM-10, JDY, AT-09).
 * SERVICE_UUID (FFE0): Servicio propietario serial.
 * CHAR_UUID (FFE1): Característica para TX/RX (Lectura/Escritura).
 */
val SERVICE_UUID: UUID = UUID.fromString("0000FFE0-0000-1000-8000-00805F9B34FB")
val CHAR_UUID: UUID = UUID.fromString("0000FFE1-0000-1000-8000-00805F9B34FB")

// Mantenemos referencias al GATT y la Característica para poder escribir datos desde la UI.
// Se usan variables globales por simplicidad académica, evitando arquitecturas complejas (MVVM).
var bluetoothGatt: BluetoothGatt? = null
var writeCharacteristic: BluetoothGattCharacteristic? = null

// ============================================================================================
// GESTIÓN DE NAVEGACIÓN
// ============================================================================================

/**
 * AppNavigation: Controlador de flujo simple.
 * Decide qué pantalla mostrar basándose en el estado de autenticación.
 */
@Composable
fun AppNavigation() {
    // Estado reactivo: Si cambia a true, Compose redibuja la UI mostrando ControlScreen
    var isLoggedIn by remember { mutableStateOf(false) }

    if (!isLoggedIn) {
        LoginScreen { isLoggedIn = true }
    } else {
        ControlScreen { isLoggedIn = false }
    }
}

// ============================================================================================
// PANTALLA 1: LOGIN (AUTENTICACIÓN)
// ============================================================================================

/**
 * Pantalla de inicio de sesión.
 * @param onLoginSuccess Lambda que se ejecuta cuando las credenciales son correctas.
 */
@Composable
fun LoginScreen(onLoginSuccess: () -> Unit) {
    // Estados locales para el formulario
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("SecureHome BLE", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(24.dp))

        // Input de Usuario
        OutlinedTextField(
            value = user,
            onValueChange = { user = it },
            label = { Text("Usuario") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Input de Contraseña (Oculta caracteres)
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), // Teclado numérico
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Feedback visual de error
        if (isError) {
            Text(
                "Credenciales Incorrectas",
                color = Color.Red,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Lógica de Validación
        Button(
            onClick = {
                // Validación hardcodeada para demostración académica
                // Usuario: admin | Pass: 1234
                if (user == "admin" && password == "1234") {
                    onLoginSuccess()
                } else {
                    isError = true
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("INGRESAR")
        }
    }
}

// ============================================================================================
// PANTALLA 2: CONTROL Y LÓGICA BLE
// ============================================================================================

/**
 * Pantalla principal que gestiona el escaneo, conexión y control de LEDs.
 */
@Composable
fun ControlScreen(onLogout: () -> Unit) {
    val context = LocalContext.current

    // Estados reactivos para la Interfaz de Usuario
    var connectionStatus by remember { mutableStateOf("Desconectado") }
    var isConnected by remember { mutableStateOf(false) }

    // Lista mutable observable para los dispositivos encontrados
    val foundDevices = remember { mutableStateListOf<BluetoothDevice>() }
    var isScanning by remember { mutableStateOf(false) }

    val adapter = BluetoothAdapter.getDefaultAdapter()

    // ----------------------------------------------------------------------------------------
    // CALLBACK DE ESCANEO (ScanCallback)
    // Se ejecuta asíncronamente cada vez que se detecta una trama de anuncio BLE.
    // ----------------------------------------------------------------------------------------
    val scanCallback = remember {
        object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                // Filtro de duplicados: Solo agregamos si la dirección MAC no está en la lista
                if (!foundDevices.any { it.address == device.address }) {
                    foundDevices.add(device)
                }
            }
        }
    }

    // ----------------------------------------------------------------------------------------
    // CALLBACK DE CONEXIÓN GATT (BluetoothGattCallback)
    // Maneja la máquina de estados de la conexión Bluetooth.
    // ----------------------------------------------------------------------------------------
    val gattCallback = remember {
        object : BluetoothGattCallback() {
            // Cambio de estado físico (Conectado/Desconectado)
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    // Actualizamos UI en el hilo principal
                    Handler(Looper.getMainLooper()).post { connectionStatus = "Buscando Servicios..." }

                    // Paso Crítico: Una vez conectados, debemos descubrir qué servicios ofrece el dispositivo
                    if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                        gatt.discoverServices()
                    }
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    Handler(Looper.getMainLooper()).post {
                        connectionStatus = "Desconectado"
                        isConnected = false
                    }
                }
            }

            // Servicios descubiertos (Mapa de características del dispositivo)
            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    val service = gatt.getService(SERVICE_UUID)
                    if (service != null) {
                        val characteristic = service.getCharacteristic(CHAR_UUID)
                        if (characteristic != null) {
                            // Éxito: Guardamos las referencias para escritura posterior
                            writeCharacteristic = characteristic
                            bluetoothGatt = gatt

                            Handler(Looper.getMainLooper()).post {
                                connectionStatus = "Conectado a LED Controller"
                                isConnected = true
                            }
                        }
                    }
                }
            }
        }
    }

    // ----------------------------------------------------------------------------------------
    // GESTIÓN DE PERMISOS (Compatibilidad API 31+ vs Legacy)
    // ----------------------------------------------------------------------------------------
    val permissionsToRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Android 12+: Requiere permisos BLUETOOTH_SCAN y BLUETOOTH_CONNECT explícitos
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.ACCESS_FINE_LOCATION)
    } else {
        // Android 11 o inferior: Requiere BLUETOOTH, ADMIN y UBICACIÓN (Obligatorio para escanear)
        arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN, Manifest.permission.ACCESS_FINE_LOCATION)
    }

    // Lanzador de solicitud de permisos del sistema
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    // ----------------------------------------------------------------------------------------
    // ESTRUCTURA VISUAL DE LA PANTALLA
    // ----------------------------------------------------------------------------------------
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Cabecera Superior
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Control LED", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = {
                // Limpieza al salir: Desconectar GATT para ahorrar batería
                if (isConnected && ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                    bluetoothGatt?.disconnect()
                }
                onLogout()
            }) {
                Text("Salir")
            }
        }

        // Tarjeta de Estado de Conexión
        Card(
            colors = CardDefaults.cardColors(containerColor = if (isConnected) Color(0xFFE8F5E9) else Color(0xFFF5F5F5)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
        ) {
            Text(
                "Estado: $connectionStatus",
                modifier = Modifier.padding(16.dp),
                color = if (isConnected) Color(0xFF2E7D32) else Color.Gray
            )
        }

        // LÓGICA DE VISTAS: Mostramos Escáner o Botones según conexión
        if (!isConnected) {
            // --- VISTA 1: ESCÁNER DE DISPOSITIVOS ---

            Button(onClick = {
                // Verificación de seguridad antes de escanear
                if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                    permissionLauncher.launch(permissionsToRequest)
                    return@Button
                }

                // Reinicio de lista y comienzo de escaneo
                foundDevices.clear()
                isScanning = true
                connectionStatus = "Escaneando..."
                adapter.bluetoothLeScanner.startScan(scanCallback)

                // Temporizador de seguridad: Detener escaneo a los 5s para ahorrar energía
                Handler(Looper.getMainLooper()).postDelayed({
                    if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
                        adapter.bluetoothLeScanner.stopScan(scanCallback)
                        isScanning = false
                        if(!isConnected) connectionStatus = "Escaneo finalizado"
                    }
                }, 5000)
            }) { Text(if(isScanning) "BUSCANDO..." else "BUSCAR DISPOSITIVOS") }

            // Lista Desplazable de Dispositivos (LazyColumn es el equivalente moderno a RecyclerView)
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
                items(foundDevices) { device ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(4.dp).clickable {
                            // Al hacer clic: Detener escaneo e intentar conectar
                            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
                                adapter.bluetoothLeScanner.stopScan(scanCallback)
                                isScanning = false
                            }
                            connectionStatus = "Conectando..."
                            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                                // autoConnect = false para forzar conexión directa inmediata
                                device.connectGatt(context, false, gattCallback)
                            }
                        },
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(device.name ?: "Dispositivo Desconocido", style = MaterialTheme.typography.titleMedium)
                            Text(device.address, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        } else {
            // --- VISTA 2: PANEL DE CONTROL ---

            Spacer(modifier = Modifier.height(20.dp))

            // Botones de Secuencias (Envían '1', '2', '3')
            BotonSecuencia(text = "Secuencia 1: Barrido", color = Color(0xFF2196F3)) { enviarBLE("1", context) }
            BotonSecuencia(text = "Secuencia 2: Policial", color = Color(0xFFFF9800)) { enviarBLE("2", context) }
            BotonSecuencia(text = "Secuencia 3: Fantástico", color = Color(0xFF9C27B0)) { enviarBLE("3", context) }

            Spacer(modifier = Modifier.height(30.dp))

            // Botón de Apagado General (Envía '0')
            Button(
                onClick = { enviarBLE("0", context) },
                colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                modifier = Modifier.fillMaxWidth().height(60.dp)
            ) {
                Text("APAGAR TODO", style = MaterialTheme.typography.titleLarge)
            }

            Spacer(modifier = Modifier.weight(1f))

            // Botón de Desconexión Manual
            OutlinedButton(
                onClick = {
                    if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                        bluetoothGatt?.disconnect()
                    }
                    isConnected = false
                    connectionStatus = "Desconectado"
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Desconectar") }
        }
    }
}

/**
 * Componente UI reutilizable para estandarizar los botones de secuencia.
 */
@Composable
fun BotonSecuencia(text: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(50.dp)
    ) {
        Text(text)
    }
}

/**
 * Función auxiliar para escritura de características BLE.
 * Maneja la compatibilidad entre versiones antiguas y nuevas de Android.
 */
fun enviarBLE(cmd: String, context: Context) {
    if (bluetoothGatt != null && writeCharacteristic != null) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {

            // Lógica de Escritura: API 33 (Tiramisu) introdujo cambios en writeCharacteristic
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                bluetoothGatt?.writeCharacteristic(writeCharacteristic!!, cmd.toByteArray(), BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            } else {
                // Método Legacy para versiones anteriores
                writeCharacteristic?.value = cmd.toByteArray()
                bluetoothGatt?.writeCharacteristic(writeCharacteristic)
            }
        }
    }
}