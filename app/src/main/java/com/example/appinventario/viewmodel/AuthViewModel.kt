package com.example.appinventario.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.appinventario.model.ModoTema
import com.example.appinventario.model.RolUsuario
import com.example.appinventario.model.Usuario
import com.example.appinventario.repository.LoginRemotoResult
import com.example.appinventario.repository.OperacionCuentaResult
import com.example.appinventario.repository.UsuarioRemoteRepository
import com.example.appinventario.util.AuthSecurityValidator
import com.example.appinventario.util.UserPreferencesManager
import com.example.appinventario.util.ValidacionCredencialesResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado inmutable de la interfaz de inicio de sesión. */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val errorEmail: String? = null,
    val errorPassword: String? = null,
    val errorGeneral: String? = null,
    val rolDetectado: RolUsuario? = null,
    val isLoading: Boolean = false,
    val loginExitoso: Boolean = false,
    val usuarioAutenticado: Usuario? = null,
    val sincronizadoConServidor: Boolean = false
)

/** Estado del formulario de registro de nuevo usuario corporativo. */
data class RegistroUsuarioUiState(
    val email: String = "",
    val nombre: String = "",
    val password: String = "",
    val confirmarPassword: String = "",
    val rolSeleccionado: RolUsuario = RolUsuario.SUPERVISOR_TERRENO,
    val telefono: String = "",
    val zonaOperativa: String = "",
    val errorEmail: String? = null,
    val errorNombre: String? = null,
    val errorPassword: String? = null,
    val errorConfirmarPassword: String? = null,
    val errorRol: String? = null,
    val errorTelefono: String? = null,
    val errorGeneral: String? = null,
    val isLoading: Boolean = false,
    val registroExitoso: Boolean = false,
    val mensajeExito: String? = null
)

/** Estado del formulario de recuperación / restablecimiento de contraseña. */
data class RecuperarPasswordUiState(
    val email: String = "",
    val nuevaPassword: String = "",
    val confirmarPassword: String = "",
    val errorEmail: String? = null,
    val errorNuevaPassword: String? = null,
    val errorConfirmarPassword: String? = null,
    val errorGeneral: String? = null,
    val isLoading: Boolean = false,
    val recuperacionExitosa: Boolean = false,
    val mensajeExito: String? = null
)

/** Estado de la pantalla de edición de perfil del usuario autenticado. */
data class PerfilUiState(
    val email: String = "",
    val rol: RolUsuario = RolUsuario.SUPERVISOR_TERRENO,
    val nombre: String = "",
    val telefono: String = "",
    val zonaOperativa: String = "",
    val errorNombre: String? = null,
    val errorTelefono: String? = null,
    val errorGeneral: String? = null,
    val isLoading: Boolean = false,
    val guardadoExitoso: Boolean = false,
    val mensajeExito: String? = null
)

class AuthViewModel(
    private val preferencesManager: UserPreferencesManager,
    private val usuarioRemoto: UsuarioRemoteRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _registroState = MutableStateFlow(RegistroUsuarioUiState())
    val registroState: StateFlow<RegistroUsuarioUiState> = _registroState.asStateFlow()

    private val _recuperarState = MutableStateFlow(RecuperarPasswordUiState())
    val recuperarState: StateFlow<RecuperarPasswordUiState> = _recuperarState.asStateFlow()

    private val _perfilState = MutableStateFlow(PerfilUiState())
    val perfilState: StateFlow<PerfilUiState> = _perfilState.asStateFlow()

    val modoTema: StateFlow<ModoTema> = preferencesManager.modoTema
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ModoTema.SISTEMA
        )

    val sesionActiva: StateFlow<Boolean> = preferencesManager.sesionActiva
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun onModoTemaChange(nuevoModo: ModoTema) {
        viewModelScope.launch {
            preferencesManager.guardarModoTema(nuevoModo)
        }
    }

    // ========================================================================
    // 1. INICIO DE SESIÓN
    // ========================================================================

    fun onEmailChange(nuevoEmail: String) {
        val rolInferido = inferirRolPorSufijo(nuevoEmail)
        _uiState.update { state ->
            state.copy(
                email = nuevoEmail,
                errorEmail = null,
                errorGeneral = null,
                rolDetectado = rolInferido
            )
        }
    }

    fun onPasswordChange(nuevaPassword: String) {
        _uiState.update { state ->
            state.copy(
                password = nuevaPassword,
                errorPassword = null,
                errorGeneral = null
            )
        }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { state ->
            state.copy(passwordVisible = !state.passwordVisible)
        }
    }

    fun usarCuentaDemo(emailDemo: String) {
        onEmailChange(emailDemo)
        onPasswordChange("Biosur2026")
    }

    fun iniciarSesion() {
        val emailActual = _uiState.value.email
        val passwordActual = _uiState.value.password

        val validacionEmail = AuthSecurityValidator.validarEmail(emailActual)
        val errorPassword = AuthSecurityValidator.validarPassword(passwordActual)

        when (validacionEmail) {
            is ValidacionCredencialesResult.Denegado -> {
                _uiState.update { state ->
                    state.copy(
                        errorEmail = validacionEmail.mensaje,
                        errorPassword = errorPassword,
                        errorGeneral = "Acceso denegado. Verifique las credenciales institucionales."
                    )
                }
                return
            }
            is ValidacionCredencialesResult.Exitoso -> {
                if (errorPassword != null) {
                    _uiState.update { state ->
                        state.copy(
                            errorEmail = null,
                            errorPassword = errorPassword,
                            errorGeneral = null
                        )
                    }
                    return
                }

                val usuarioLocal = Usuario(
                    email = validacionEmail.emailSanitizado,
                    nombre = AuthSecurityValidator.inferirNombreDesdeEmail(validacionEmail.emailSanitizado),
                    rol = validacionEmail.rol
                )

                if (usuarioRemoto == null) {
                    completarLogin(usuarioLocal, sincronizado = false)
                    return
                }

                _uiState.update { state ->
                    state.copy(
                        errorEmail = null,
                        errorPassword = null,
                        errorGeneral = null,
                        isLoading = true
                    )
                }
                viewModelScope.launch {
                    when (val resultado = usuarioRemoto.login(usuarioLocal.email, usuarioLocal.nombre, passwordActual)) {
                        is LoginRemotoResult.Exitoso -> completarLogin(resultado.usuario, sincronizado = true)
                        is LoginRemotoResult.Rechazado -> _uiState.update { state ->
                            state.copy(isLoading = false, errorGeneral = resultado.mensaje)
                        }
                        LoginRemotoResult.SinConexion -> completarLogin(usuarioLocal, sincronizado = false)
                    }
                }
            }
        }
    }

    private fun completarLogin(usuario: Usuario, sincronizado: Boolean) {
        viewModelScope.launch {
            preferencesManager.guardarSesionUsuario(usuario.email)
        }

        _uiState.update { state ->
            state.copy(
                errorEmail = null,
                errorPassword = null,
                errorGeneral = null,
                isLoading = false,
                usuarioAutenticado = usuario,
                sincronizadoConServidor = sincronizado,
                loginExitoso = true
            )
        }
    }

    fun onLoginHandled() {
        _uiState.update { state -> state.copy(loginExitoso = false) }
    }

    fun cerrarSesion() {
        viewModelScope.launch {
            preferencesManager.cerrarSesion()
        }
        _uiState.update { LoginUiState() }
        _perfilState.update { PerfilUiState() }
    }

    // ========================================================================
    // 2. REGISTRO DE NUEVO USUARIO (POST /api/usuarios/registro)
    // ========================================================================

    fun onRegistroEmailChange(valor: String) {
        val rolSugerido = inferirRolPorSufijo(valor)
        _registroState.update { state ->
            state.copy(
                email = valor,
                rolSeleccionado = rolSugerido ?: state.rolSeleccionado,
                errorEmail = null,
                errorRol = null,
                errorGeneral = null
            )
        }
    }

    fun onRegistroNombreChange(valor: String) {
        _registroState.update { it.copy(nombre = valor, errorNombre = null, errorGeneral = null) }
    }

    fun onRegistroPasswordChange(valor: String) {
        _registroState.update { it.copy(password = valor, errorPassword = null, errorGeneral = null) }
    }

    fun onRegistroConfirmarPasswordChange(valor: String) {
        _registroState.update { it.copy(confirmarPassword = valor, errorConfirmarPassword = null, errorGeneral = null) }
    }

    fun onRegistroRolChange(rol: RolUsuario) {
        _registroState.update { it.copy(rolSeleccionado = rol, errorRol = null, errorGeneral = null) }
    }

    fun onRegistroTelefonoChange(valor: String) {
        _registroState.update { it.copy(telefono = valor, errorTelefono = null, errorGeneral = null) }
    }

    fun onRegistroZonaChange(valor: String) {
        _registroState.update { it.copy(zonaOperativa = valor, errorGeneral = null) }
    }

    fun limpiarEstadoRegistro() {
        _registroState.value = RegistroUsuarioUiState()
    }

    fun registrarUsuario() {
        val s = _registroState.value
        val validacionEmail = AuthSecurityValidator.validarEmail(s.email)
        val errorNombre = AuthSecurityValidator.validarNombreCompleto(s.nombre)
        val errorPassword = AuthSecurityValidator.validarPasswordSegura(s.password)
        val errorConfirm = AuthSecurityValidator.validarConfirmacionPassword(s.password, s.confirmarPassword)
        val errorTelefono = AuthSecurityValidator.validarTelefonoOpcional(s.telefono)

        val errorEmail = (validacionEmail as? ValidacionCredencialesResult.Denegado)?.mensaje
        val errorRol = if (validacionEmail is ValidacionCredencialesResult.Exitoso) {
            AuthSecurityValidator.validarRolParaDominio(s.rolSeleccionado, validacionEmail.rol)
        } else {
            null
        }

        if (listOf(errorEmail, errorNombre, errorPassword, errorConfirm, errorRol, errorTelefono).any { it != null }) {
            _registroState.update {
                it.copy(
                    errorEmail = errorEmail,
                    errorNombre = errorNombre,
                    errorPassword = errorPassword,
                    errorConfirmarPassword = errorConfirm,
                    errorRol = errorRol,
                    errorTelefono = errorTelefono,
                    errorGeneral = "Corrige los campos marcados antes de registrar la cuenta."
                )
            }
            return
        }

        val emailLimpio = (validacionEmail as ValidacionCredencialesResult.Exitoso).emailSanitizado
        val remoto = usuarioRemoto
        if (remoto == null) {
            _registroState.update {
                it.copy(errorGeneral = "Servicio remoto de usuarios no configurado.")
            }
            return
        }

        _registroState.update { it.copy(isLoading = true, errorGeneral = null) }
        viewModelScope.launch {
            when (
                val resultado = remoto.registrarUsuario(
                    email = emailLimpio,
                    nombre = s.nombre.trim(),
                    password = s.password,
                    rol = s.rolSeleccionado,
                    telefono = s.telefono.trim().ifBlank { null },
                    zonaOperativa = s.zonaOperativa.trim().ifBlank { null }
                )
            ) {
                is OperacionCuentaResult.Exitoso -> {
                    _registroState.update {
                        it.copy(
                            isLoading = false,
                            registroExitoso = true,
                            mensajeExito = resultado.mensaje,
                            errorGeneral = null
                        )
                    }
                    // Prellena el correo en la pantalla de login para facilitar el ingreso
                    onEmailChange(emailLimpio)
                }
                is OperacionCuentaResult.Error -> {
                    _registroState.update {
                        it.copy(isLoading = false, errorGeneral = resultado.mensaje)
                    }
                }
                OperacionCuentaResult.SinConexion -> {
                    _registroState.update {
                        it.copy(
                            isLoading = false,
                            errorGeneral = "No fue posible conectar con ms-usuarios. Verifica la red o el servidor."
                        )
                    }
                }
            }
        }
    }

    // ========================================================================
    // 3. RECUPERAR / RESTABLECER CONTRASEÑA (PUT /api/usuarios/recuperar-password)
    // ========================================================================

    fun onRecuperarEmailChange(valor: String) {
        _recuperarState.update { it.copy(email = valor, errorEmail = null, errorGeneral = null) }
    }

    fun onRecuperarNuevaPasswordChange(valor: String) {
        _recuperarState.update { it.copy(nuevaPassword = valor, errorNuevaPassword = null, errorGeneral = null) }
    }

    fun onRecuperarConfirmarPasswordChange(valor: String) {
        _recuperarState.update { it.copy(confirmarPassword = valor, errorConfirmarPassword = null, errorGeneral = null) }
    }

    fun limpiarEstadoRecuperacion() {
        _recuperarState.value = RecuperarPasswordUiState()
    }

    fun recuperarPassword() {
        val s = _recuperarState.value
        val validacionEmail = AuthSecurityValidator.validarEmail(s.email)
        val errorEmail = (validacionEmail as? ValidacionCredencialesResult.Denegado)?.mensaje
        val errorNueva = AuthSecurityValidator.validarPasswordSegura(s.nuevaPassword)
        val errorConfirm = AuthSecurityValidator.validarConfirmacionPassword(s.nuevaPassword, s.confirmarPassword)

        if (listOf(errorEmail, errorNueva, errorConfirm).any { it != null }) {
            _recuperarState.update {
                it.copy(
                    errorEmail = errorEmail,
                    errorNuevaPassword = errorNueva,
                    errorConfirmarPassword = errorConfirm,
                    errorGeneral = "Revisa los campos antes de restablecer la contraseña."
                )
            }
            return
        }

        val emailLimpio = (validacionEmail as ValidacionCredencialesResult.Exitoso).emailSanitizado
        val remoto = usuarioRemoto
        if (remoto == null) {
            _recuperarState.update {
                it.copy(errorGeneral = "Servicio remoto de usuarios no configurado.")
            }
            return
        }

        _recuperarState.update { it.copy(isLoading = true, errorGeneral = null) }
        viewModelScope.launch {
            when (
                val resultado = remoto.recuperarPassword(
                    email = emailLimpio,
                    nuevaPassword = s.nuevaPassword,
                    confirmarPassword = s.confirmarPassword
                )
            ) {
                is OperacionCuentaResult.Exitoso -> {
                    _recuperarState.update {
                        it.copy(
                            isLoading = false,
                            recuperacionExitosa = true,
                            mensajeExito = resultado.mensaje,
                            errorGeneral = null
                        )
                    }
                    onEmailChange(emailLimpio)
                }
                is OperacionCuentaResult.Error -> {
                    _recuperarState.update {
                        it.copy(isLoading = false, errorGeneral = resultado.mensaje)
                    }
                }
                OperacionCuentaResult.SinConexion -> {
                    _recuperarState.update {
                        it.copy(
                            isLoading = false,
                            errorGeneral = "Sin conexión con ms-usuarios. Intenta nuevamente cuando haya red."
                        )
                    }
                }
            }
        }
    }

    // ========================================================================
    // 4. EDITAR PERFIL (PUT /api/usuarios/perfil)
    // ========================================================================

    fun cargarPerfilActual() {
        val usuario = _uiState.value.usuarioAutenticado ?: return
        _perfilState.value = PerfilUiState(
            email = usuario.email,
            rol = usuario.rol,
            nombre = usuario.nombre,
            telefono = usuario.telefono.orEmpty(),
            zonaOperativa = usuario.zonaOperativa.orEmpty()
        )
    }

    fun onPerfilNombreChange(valor: String) {
        _perfilState.update {
            it.copy(nombre = valor, errorNombre = null, errorGeneral = null, guardadoExitoso = false, mensajeExito = null)
        }
    }

    fun onPerfilTelefonoChange(valor: String) {
        _perfilState.update {
            it.copy(telefono = valor, errorTelefono = null, errorGeneral = null, guardadoExitoso = false, mensajeExito = null)
        }
    }

    fun onPerfilZonaChange(valor: String) {
        _perfilState.update {
            it.copy(zonaOperativa = valor, errorGeneral = null, guardadoExitoso = false, mensajeExito = null)
        }
    }

    fun actualizarPerfil(onExito: (Usuario) -> Unit = {}) {
        val s = _perfilState.value
        if (s.email.isBlank()) {
            _perfilState.update { it.copy(errorGeneral = "No hay una sesión activa para actualizar.") }
            return
        }

        val errorNombre = AuthSecurityValidator.validarNombreCompleto(s.nombre)
        val errorTelefono = AuthSecurityValidator.validarTelefonoOpcional(s.telefono)

        if (errorNombre != null || errorTelefono != null) {
            _perfilState.update {
                it.copy(
                    errorNombre = errorNombre,
                    errorTelefono = errorTelefono,
                    errorGeneral = "Corrige los campos marcados para guardar tu perfil."
                )
            }
            return
        }

        val nombreLimpio = s.nombre.trim()
        val telefonoLimpio = s.telefono.trim().ifBlank { null }
        val zonaLimpia = s.zonaOperativa.trim().ifBlank { null }

        val usuarioLocalActualizado = Usuario(
            email = s.email,
            nombre = nombreLimpio,
            rol = s.rol,
            telefono = telefonoLimpio,
            zonaOperativa = zonaLimpia
        )

        val remoto = usuarioRemoto
        if (remoto == null) {
            aplicarActualizacionPerfilLocal(usuarioLocalActualizado, "Perfil actualizado localmente.", onExito)
            return
        }

        _perfilState.update { it.copy(isLoading = true, errorGeneral = null, guardadoExitoso = false) }
        viewModelScope.launch {
            when (
                val resultado = remoto.actualizarPerfil(
                    email = s.email,
                    nombre = nombreLimpio,
                    telefono = telefonoLimpio,
                    zonaOperativa = zonaLimpia
                )
            ) {
                is OperacionCuentaResult.Exitoso -> {
                    val actualizado = resultado.usuario ?: usuarioLocalActualizado
                    aplicarActualizacionPerfilLocal(actualizado, resultado.mensaje, onExito)
                }
                is OperacionCuentaResult.Error -> {
                    _perfilState.update {
                        it.copy(isLoading = false, errorGeneral = resultado.mensaje)
                    }
                }
                OperacionCuentaResult.SinConexion -> {
                    aplicarActualizacionPerfilLocal(
                        usuarioLocalActualizado,
                        "Perfil actualizado en modo local (sin conexión con el servidor).",
                        onExito
                    )
                }
            }
        }
    }

    private fun aplicarActualizacionPerfilLocal(
        usuarioActualizado: Usuario,
        mensaje: String,
        onExito: (Usuario) -> Unit
    ) {
        _uiState.update { it.copy(usuarioAutenticado = usuarioActualizado) }
        _perfilState.update {
            it.copy(
                nombre = usuarioActualizado.nombre,
                telefono = usuarioActualizado.telefono.orEmpty(),
                zonaOperativa = usuarioActualizado.zonaOperativa.orEmpty(),
                isLoading = false,
                guardadoExitoso = true,
                mensajeExito = mensaje,
                errorGeneral = null
            )
        }
        onExito(usuarioActualizado)
    }

    private fun inferirRolPorSufijo(email: String): RolUsuario? {
        val limpio = email.trim().lowercase()
        return when {
            limpio.endsWith("@operario.biosur.cl") -> RolUsuario.OPERARIO_TERRENO
            limpio.endsWith("@biosur.cl") -> RolUsuario.SUPERVISOR_TERRENO
            limpio.endsWith("@operaciones.biosur.cl") -> RolUsuario.JEFE_OPERACIONES
            limpio.endsWith("@administracion.biosur.cl") -> RolUsuario.ADMINISTRADOR
            else -> null
        }
    }
}