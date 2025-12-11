# 🏠 SecureHome BLE LED Controller

## ✍️ Descripción del Proyecto
Este proyecto es una aplicación de control de hardware de plataforma cruzada (Android y Arduino) diseñada para gestionar de forma remota **tres secuencias de luces LED** a través de la comunicación **Bluetooth Low Energy (BLE)**.

El objetivo principal es demostrar la implementación de una **Máquina de Estados Simple** en el firmware de Arduino, activada por comandos de un solo byte ('1', '2', '3', '0') enviados desde una aplicación moderna de Android (construida con Jetpack Compose).

## 🚀 Tecnologías y Componentes

| Componente | Tecnología / Lenguaje | Propósito |
| :--- | :--- | :--- |
| **Aplicación Móvil** | Kotlin, Jetpack Compose | Interfaz de usuario (UI), Escaneo BLE, Conexión GATT. |
| **Firmware** | C++ (Arduino) | Lógica de secuencias LED, manejo del puerto `SoftwareSerial`. |
| **Hardware** | Arduino Uno, Módulo Bluetooth (HM-10/AT-09) | Controlador físico y comunicación inalámbrica. |
| **Build System** | Gradle (Kotlin DSL) | Gestión de dependencias y versiones de SDK. |

## 🔌 Diagrama de Conexión de Hardware

El proyecto utiliza 10 LEDs. Es crucial remapear los pines 10 y 11 para dedicarlos al módulo Bluetooth, utilizando los pines D12 y D13 para los últimos dos LEDs.

| Conexión Arduino | Componente | Notas |
| :--- | :--- | :--- |
| **Pines D2 - D9** | 8 LEDs | Conexión secuencial estándar. |
| **Pin D10 (RX SoftwareSerial)** | **TX** del Módulo Bluetooth | Pin de recepción de datos (Arduino). |
| **Pin D11 (TX SoftwareSerial)** | **RX** del Módulo Bluetooth | Pin de transmisión de datos (Arduino). |
| **Pines D12 - D13** | LED 9 y LED 10 | Sustituyen a D10 y D11 en el código. |

## 💡 Firmware (Arduino)

El código de Arduino está configurado para esperar comandos a 9600 baudios en el puerto `SoftwareSerial`. La lógica principal reside en un `switch` dentro del `loop()`.

| Comando (App) | Función Ejecutada | Descripción de la Secuencia |
| :--- | :--- | :--- |
| **`'1'`** | `secuenciaBarrido()` | Enciende los 10 LEDs en orden, del 1 al 10. |
| **`'2'`** | `secuenciaImpares()` | Alterna entre LEDs impares y LEDs pares (Efecto Policial). |
| **`'3'`** | `secuenciaCentro()` | Enciende los LEDs desde los extremos hacia el centro (Efecto Auto Fantástico). |
| **`'0'`** | `apagarTodos()` | Apaga todos los LEDs y detiene la ejecución del bucle. |

> **Nota Técnica:** Las funciones de secuencia incluyen un chequeo de interrupción (`if(miBT.available()) return;`) para permitir que la placa cambie inmediatamente de secuencia si el usuario presiona otro botón, sin terminar el patrón en curso.

## 📱 Instalación y Uso de la App (Android Studio)

### A. Requisitos

* **Android Studio** (Versión moderna).
* **Arduino Uno** con firmware cargado.
* Dispositivo Android con **Bluetooth y Ubicación** habilitados.

### B. Flujo de la App

1.  **Ejecución:** Carga el proyecto en Android Studio y ejecuta la App en tu dispositivo Android.
2.  **Login:** Ingresa las credenciales para acceder al panel de control:
    * **Usuario:** `admin`
    * **Contraseña:** `1234`
3.  **Escaneo BLE:** Presiona **"BUSCAR DISPOSITIVOS"**.
4.  **Conexión:** Toca el nombre de tu módulo Bluetooth (ej. HMSoft, JDY-31). El estado debe cambiar a **"Conectado a LED Controller"**.
5.  **Control:** Utiliza los 4 botones de secuencia para enviar los comandos al Arduino.

## ⚙️ Estructura del Proyecto

* `MainActivity.kt`: Lógica de la App (Login, Escaneo BLE, Conexión GATT y UI con Jetpack Compose).
* `build.gradle.kts`: Configuración de compilación, incluyendo el plugin de Compose y la gestión de dependencias (BOM).
* `AndroidManifest.xml`: Define los permisos necesarios para la operación BLE (`BLUETOOTH_SCAN`, `ACCESS_FINE_LOCATION`).
* `Secuencias.ino` (o nombre similar): El código de firmware de Arduino.
* `.gitattributes`: Archivo esencial para normalizar los saltos de línea (LF) entre Windows y Mac/Linux, asegurando la portabilidad del código.
