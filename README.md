# Biosur Terreno – Sistema de gestión operacional en terreno

Aplicación móvil nativa Android desarrollada para la empresa **Biosur SpA**, especializada en servicios sanitarios industriales, mantenimiento de plantas elevadoras de aguas servidas (PEAS), limpieza de fosas sépticas y atención de contingencias sanitarias en la Región del Biobío.

Proyecto correspondiente a la asignatura **DSY1105 – Desarrollo de Aplicaciones Móviles** (Duoc UC, Experiencia 2 y Experiencia 3 / Evaluación Parcial 4 y 5).
Repositorio del *backend* en Spring Boot: [BiosurTerreno_Backend_Grupo3](https://github.com/FerB22/BiosurTerreno_Backend_Grupo3).

---

## Integrantes del equipo (Grupo 3)

- **Fernando Barra Muñoz (`FerB22`):** diseño de interfaz en Jetpack Compose (Material 3), navegación adaptativa, validaciones de seguridad (*Default Deny* / *Least Privilege*), recursos nativos de hardware (cámara, GPS y generación de informe PDF), microservicio `ms-usuarios`, integración con API externa Open-Meteo, batería de pruebas unitarias y firmado del APK.
- **Esteban Medina (`estmedinat`):** persistencia local con Room Database (DAO y repositorio), desarrollo del microservicio `ms-servicios` en Spring Boot e integración remota CRUD (`ServicioApiService`) entre la aplicación móvil y `ms-servicios`.

---

## Funcionalidades implementadas

- **Lenguaje y arquitectura:** Kotlin 2.0+ con **Jetpack Compose (Material 3)** bajo patrón **MVVM** (Model-View-ViewModel) y gestión reactiva mediante `StateFlow`.
- **Diseño adaptativo y tema visual:** soporte para pantallas compactas (`NavigationBar`) y extendidas (`NavigationRail` con `WindowSizeClass`), más selector de 3 modos de contraste (Claro, Según sistema y Oscuro) persistido con DataStore.
- **Seguridad institucional y gestión de cuentas (4 roles):**
  - Política de denegación por defecto (*Default Deny*) y menor privilegio (*Least Privilege*) mediante `AuthSecurityValidator` para los 4 dominios corporativos autorizados: `@operario.biosur.cl` (`OPERARIO_TERRENO`), `@biosur.cl` (`SUPERVISOR_TERRENO`), `@operaciones.biosur.cl` (`JEFE_OPERACIONES`) y `@administracion.biosur.cl` (`ADMINISTRADOR`).
  - Flujos completos conectados a `ms-usuarios` con contraseñas cifradas (`PBKDF2WithHmacSHA256`) y respaldo fuera de línea (*offline-first*): inicio de sesión (`LoginScreen`), registro de nuevo usuario (`RegistroUsuarioScreen`), recuperación de contraseña (`RecuperarPasswordScreen`) y edición de perfil corporativo (`PerfilScreen`).
- **Gestión CRUD de faenas en terreno:** registro de órdenes (programadas o ejecutadas), búsqueda y métricas KPI en `HomeScreen`, catálogo tarifario de recursos (`RecursoTarifario.kt`) con cálculo automático de costos, cambio de estado operativo y eliminación con diálogo de confirmación según privilegios del rol.
- **Recursos nativos de hardware:**
  1. **Cámara fotográfica:** captura pericial dual («Foto antes» y «Foto después») con `ActivityResultContracts.TakePicture()`, `FileProvider` y visor a pantalla completa.
  2. **Georreferenciación satelital (GPS):** `FusedLocationProviderClient` con lectura híbrida y respaldo defensivo para interiores.
  3. **Exportación de informe PDF:** generación nativa de reportes técnicos con las fotografías capturadas mediante `PdfInformeUtil.kt` y compartición segura con `FileProvider`.
- **Consumo de API externa (Open-Meteo):** tarjeta meteorológica en tiempo real integrada en `HomeScreen` con las coordenadas de la faena, sin interferir con los microservicios propios.
- **Pruebas unitarias (JUnit 4 + MockK + Coroutines Test):** **90 pruebas unitarias aprobadas (`0` fallos)** en la aplicación móvil distribuidas en `AuthSecurityValidatorTest`, `AuthViewModelTest`, `ServicioViewModelTest`, `ServicioRepositoryTest` (Room + `ServicioApiService`), `UsuarioRemoteRepositoryTest`, `ClimaRepositoryTest` y `EftNuevasFuncionalidadesTest`, complementadas con **26 pruebas** de servicio y controlador en `ms-usuarios`.

---

## Endpoints utilizados

### 1. Microservicio propio `ms-usuarios` (Spring Boot — puerto `8082`)
Base URL: `http://10.0.2.2:8082/` (emulador) o `http://localhost:8082/` (teléfono físico con `adb reverse`).

| Método | Endpoint | Uso en la aplicación |
| :--- | :--- | :--- |
| `POST` | `/api/usuarios/login` | Autenticación corporativa con validación de contraseña y rol (`AuthViewModel` / `UsuarioRemoteRepository`). |
| `POST` | `/api/usuarios/registro` | Registro de nueva cuenta corporativa con cifrado PBKDF2 y validación de rol por dominio (`RegistroUsuarioScreen`). |
| `PUT` | `/api/usuarios/recuperar-password` | Restablecimiento de contraseña para cuentas corporativas activas (`RecuperarPasswordScreen`). |
| `PUT` | `/api/usuarios/perfil` | Actualización de nombre completo, teléfono y zona operativa del usuario en sesión (`PerfilScreen`). |
| `GET` | `/api/usuarios` | Listado de usuarios corporativos registrados. |
| `GET` | `/api/usuarios/{email}` | Consulta de perfil por correo electrónico. |
| `POST` | `/api/usuarios` | Creación o actualización administrativa de usuarios corporativos. |
| `DELETE` | `/api/usuarios/{email}` | Eliminación de usuario. |

### 2. Microservicio propio `ms-servicios` (Spring Boot — puerto `8081`)
Base URL: `http://10.0.2.2:8081/` (emulador) o `http://localhost:8081/` (teléfono físico con `adb reverse`).

| Método | Endpoint | Uso en la aplicación |
| :--- | :--- | :--- |
| `GET` | `/api/servicios` | Sincronización inicial de faenas hacia Room (`ServicioRepository.sincronizarDesdeBackend`). |
| `POST` | `/api/servicios` | Registro de nueva orden de servicio desde `RegistroServicioScreen`. |
| `PUT` | `/api/servicios/{id}` | Actualización del estado operativo de la faena desde `DetalleServicioScreen`. |
| `DELETE` | `/api/servicios/{id}` | Eliminación de la faena desde `DetalleServicioScreen`. |

### 3. API externa pública: Open-Meteo
Base URL: `https://api.open-meteo.com/` (sin clave de API).

| Método | Endpoint | Uso en la aplicación |
| :--- | :--- | :--- |
| `GET` | `/v1/forecast?latitude={lat}&longitude={lon}&current=temperature_2m,wind_speed_10m,weather_code` | Consulta del clima actual en terreno (`ClimaApiService` / `ClimaRepository`) mostrada en `HomeScreen`. |

---

## Estructura modular del proyecto

```text
com.example.appinventario
├── data/remote/            # RetrofitClient, UsuarioApiService, ServicioApiService y ClimaApiService
├── model/                  # Entidades Room y dominio (Servicio, Usuario, RolUsuario, ModoTema, RecursoTarifario, Screen, AppDatabase)
├── repository/             # ServicioDao, UsuarioDao, ServicioRepository, UsuarioRemoteRepository y ClimaRepository
├── ui/
│   ├── navigation/         # Grafo de navegación Compose adaptativo (BiosurNavGraph)
│   ├── screens/            # LoginScreen, RegistroUsuarioScreen, RecuperarPasswordScreen, PerfilScreen, HomeScreen, RegistroServicioScreen, DetalleServicioScreen, ConfiguracionScreen
│   └── theme/              # Tokens Material 3 (Color, Theme, Type)
├── util/                   # AuthSecurityValidator, CameraUtil, ClimaUtil, PdfInformeUtil, UserPreferencesManager
└── viewmodel/              # ServicioViewModel, AuthViewModel, AppViewModelFactory y ClimaUiState
```

---

## Pasos para ejecutar

### Prerrequisitos
- Android Studio Ladybug o superior, JDK 21 y Android SDK Platform 35.
- Emulador Android (API 34+) o dispositivo físico con depuración USB activada.

### 1. Iniciar el *backend* local (Spring Boot)
En el repositorio [`BiosurTerreno_Backend_Grupo3`](https://github.com/FerB22/BiosurTerreno_Backend_Grupo3), arrancar ambos microservicios (cada uno expone Swagger en `/swagger-ui.html`):
```powershell
# Terminal 1 — ms-usuarios (puerto 8082)
cd ms-usuarios
java -jar target\ms-usuarios-0.0.1-SNAPSHOT.jar

# Terminal 2 — ms-servicios (puerto 8081)
cd ms-servicios
java -jar target\ms-servicios-0.0.1-SNAPSHOT.jar
```
Si se utiliza un teléfono físico por USB, enlazar los puertos locales:
```powershell
adb reverse tcp:8082 tcp:8082
adb reverse tcp:8081 tcp:8081
```

### 2. Ejecutar pruebas unitarias
```powershell
./gradlew testDebugUnitTest
```

### 3. Compilar e instalar el APK firmado de producción
```powershell
./gradlew assembleRelease
adb install -r "release/app-release.apk"
```

---

## APK firmado y almacén de claves (`.jks`)

- **APK firmado disponible en el repositorio:** [`release/app-release.apk`](release/app-release.apk) (`10,01 MB`).
- **Almacén de claves (keystore):** [`app/biosur-release.jks`](app/biosur-release.jks) (alias `biosur`), configurado en [`app/build.gradle.kts`](app/build.gradle.kts) mediante el bloque `signingConfigs.create("release")`.

![Verificación criptográfica del APK firmado y keystore](docs/evidencia_apk_jks.png)

---

## Planificación colaborativa (GitHub y Jira)

- **Control de versiones (GitHub):** trabajo coordinado en [`AppBiosurTerreno_Grupo3`](https://github.com/FerB22/AppBiosurTerreno_Grupo3) y [`BiosurTerreno_Backend_Grupo3`](https://github.com/FerB22/BiosurTerreno_Backend_Grupo3) mediante ramas dedicadas (`main` y rama de integración `Esteban`) con *commits* diferenciados por integrante.
- **Gestión de tareas (Jira):** planificación distribuida de historias y tareas técnicas para la Experiencia 3 cubriendo diseño de microservicios (`ms-usuarios` con registro, recuperación y perfil, y `ms-servicios`), gestión de 4 roles corporativos, integración Retrofit + Open-Meteo, pruebas unitarias con MockK y JUnit 5, generación de APK firmado y preparación de la defensa.

![Tablero Jira con planificación distribuida](docs/evidencia_jira.png)