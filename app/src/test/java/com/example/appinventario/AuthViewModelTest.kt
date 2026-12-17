package com.example.appinventario

import com.example.appinventario.model.ModoTema
import com.example.appinventario.model.RolUsuario
import com.example.appinventario.model.Usuario
import com.example.appinventario.repository.LoginRemotoResult
import com.example.appinventario.repository.OperacionCuentaResult
import com.example.appinventario.repository.UsuarioRemoteRepository
import com.example.appinventario.util.UserPreferencesManager
import com.example.appinventario.viewmodel.AuthViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pruebas unitarias de [AuthViewModel]: login (Default Deny + Least Privilege), registro de usuario,
 * recuperación de contraseña y edición de perfil contra ms-usuarios (simulado con MockK).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private lateinit var preferencias: UserPreferencesManager
    private lateinit var remoto: UsuarioRemoteRepository

    private val emailValido = "fernando.barra@biosur.cl"
    private val passwordValida = "Biosur2026"

    @Before
    fun preparar() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        preferencias = mockk(relaxed = true)
        every { preferencias.modoTema } returns flowOf(ModoTema.SISTEMA)
        every { preferencias.sesionActiva } returns flowOf(false)
        remoto = mockk()
    }

    @After
    fun limpiar() {
        Dispatchers.resetMain()
    }

    private fun AuthViewModel.ingresar(email: String = emailValido, password: String = passwordValida) {
        onEmailChange(email)
        onPasswordChange(password)
        iniciarSesion()
    }

    // ---- LOGIN Y SESIÓN ----

    @Test
    fun iniciarSesion_servidorAceptaCuenta_usaUsuarioRemotoYPersisteSesion() {
        val usuarioServidor = Usuario(emailValido, "Fernando Barra Muñoz", RolUsuario.SUPERVISOR_TERRENO)
        coEvery {
            remoto.login(emailValido, "Fernando Barra", passwordValida)
        } returns LoginRemotoResult.Exitoso(usuarioServidor)
        val vm = AuthViewModel(preferencias, remoto)

        vm.ingresar()

        val estado = vm.uiState.value
        assertTrue(estado.loginExitoso)
        assertTrue(estado.sincronizadoConServidor)
        assertFalse(estado.isLoading)
        assertEquals("Fernando Barra Muñoz", estado.usuarioAutenticado?.nombre)
        coVerify(exactly = 1) { preferencias.guardarSesionUsuario(emailValido) }
    }

    @Test
    fun iniciarSesion_servidorRechazaCuenta_muestraErrorYNoPersisteSesion() {
        coEvery { remoto.login(any(), any(), any()) } returns LoginRemotoResult.Rechazado("El servidor denegó el acceso")
        val vm = AuthViewModel(preferencias, remoto)

        vm.ingresar()

        val estado = vm.uiState.value
        assertFalse(estado.loginExitoso)
        assertFalse(estado.isLoading)
        assertEquals("El servidor denegó el acceso", estado.errorGeneral)
        assertNull(estado.usuarioAutenticado)
        coVerify(exactly = 0) { preferencias.guardarSesionUsuario(any()) }
    }

    @Test
    fun iniciarSesion_sinConexion_continuaConRespaldoLocal() {
        coEvery { remoto.login(any(), any(), any()) } returns LoginRemotoResult.SinConexion
        val vm = AuthViewModel(preferencias, remoto)

        vm.ingresar()

        val estado = vm.uiState.value
        assertTrue(estado.loginExitoso)
        assertFalse(estado.sincronizadoConServidor)
        assertEquals("Fernando Barra", estado.usuarioAutenticado?.nombre)
        assertEquals(RolUsuario.SUPERVISOR_TERRENO, estado.usuarioAutenticado?.rol)
        coVerify(exactly = 1) { preferencias.guardarSesionUsuario(emailValido) }
    }

    @Test
    fun iniciarSesion_sinRepositorioRemoto_autenticaSoloConValidacionLocal() {
        val vm = AuthViewModel(preferencias)

        vm.ingresar(email = "gilda.orellana@administracion.biosur.cl")

        val estado = vm.uiState.value
        assertTrue(estado.loginExitoso)
        assertEquals(RolUsuario.ADMINISTRADOR, estado.usuarioAutenticado?.rol)
    }

    @Test
    fun iniciarSesion_dominioNoAutorizado_deniegaYNoConsultaAlServidor() {
        val vm = AuthViewModel(preferencias, remoto)

        vm.ingresar(email = "intruso@gmail.com")

        val estado = vm.uiState.value
        assertFalse(estado.loginExitoso)
        assertNotNull(estado.errorEmail)
        assertNotNull(estado.errorGeneral)
        coVerify(exactly = 0) { remoto.login(any(), any(), any()) }
    }

    @Test
    fun iniciarSesion_passwordCorta_muestraErrorYNoConsultaAlServidor() {
        val vm = AuthViewModel(preferencias, remoto)

        vm.ingresar(password = "123")

        val estado = vm.uiState.value
        assertFalse(estado.loginExitoso)
        assertNotNull(estado.errorPassword)
        coVerify(exactly = 0) { remoto.login(any(), any(), any()) }
    }

    @Test
    fun iniciarSesion_passwordEnBlanco_muestraError() {
        val vm = AuthViewModel(preferencias, remoto)

        vm.ingresar(password = "      ")

        assertNotNull(vm.uiState.value.errorPassword)
        assertFalse(vm.uiState.value.loginExitoso)
    }

    @Test
    fun onEmailChange_infiereRolSegunDominioEnLos4Niveles() {
        val vm = AuthViewModel(preferencias)

        vm.onEmailChange("x@operario.biosur.cl")
        assertEquals(RolUsuario.OPERARIO_TERRENO, vm.uiState.value.rolDetectado)

        vm.onEmailChange("x@biosur.cl")
        assertEquals(RolUsuario.SUPERVISOR_TERRENO, vm.uiState.value.rolDetectado)

        vm.onEmailChange("x@operaciones.biosur.cl")
        assertEquals(RolUsuario.JEFE_OPERACIONES, vm.uiState.value.rolDetectado)

        vm.onEmailChange("x@administracion.biosur.cl")
        assertEquals(RolUsuario.ADMINISTRADOR, vm.uiState.value.rolDetectado)

        vm.onEmailChange("x@otro.com")
        assertNull(vm.uiState.value.rolDetectado)
    }

    @Test
    fun usarCuentaDemo_cargaCorreoYContrasenaDeDemostracion() {
        val vm = AuthViewModel(preferencias)

        vm.usarCuentaDemo("esteban.medina@biosur.cl")

        assertEquals("esteban.medina@biosur.cl", vm.uiState.value.email)
        assertEquals("Biosur2026", vm.uiState.value.password)
    }

    @Test
    fun onTogglePasswordVisibility_alternaLaVisibilidad() {
        val vm = AuthViewModel(preferencias)

        assertFalse(vm.uiState.value.passwordVisible)
        vm.onTogglePasswordVisibility()
        assertTrue(vm.uiState.value.passwordVisible)
        vm.onTogglePasswordVisibility()
        assertFalse(vm.uiState.value.passwordVisible)
    }

    @Test
    fun onLoginHandled_reiniciaLaBanderaDeLoginExitoso() {
        val vm = AuthViewModel(preferencias)
        vm.ingresar()
        assertTrue(vm.uiState.value.loginExitoso)

        vm.onLoginHandled()

        assertFalse(vm.uiState.value.loginExitoso)
    }

    @Test
    fun cerrarSesion_limpiaElEstadoYLaSesionPersistida() {
        val vm = AuthViewModel(preferencias)
        vm.ingresar()

        vm.cerrarSesion()

        assertEquals("", vm.uiState.value.email)
        assertNull(vm.uiState.value.usuarioAutenticado)
        coVerify(exactly = 1) { preferencias.cerrarSesion() }
    }

    @Test
    fun onModoTemaChange_guardaLaPreferenciaEnDataStore() {
        val vm = AuthViewModel(preferencias)

        vm.onModoTemaChange(ModoTema.OSCURO)

        coVerify(exactly = 1) { preferencias.guardarModoTema(ModoTema.OSCURO) }
    }

    // ---- REGISTRO DE USUARIO ----

    @Test
    fun registrarUsuario_datosValidos_registraEnServidorYPrellenaLogin() {
        val usuarioCreado = Usuario(
            email = "camila.rojas@operaciones.biosur.cl",
            nombre = "Camila Rojas",
            rol = RolUsuario.JEFE_OPERACIONES
        )
        coEvery {
            remoto.registrarUsuario(
                email = "camila.rojas@operaciones.biosur.cl",
                nombre = "Camila Rojas",
                password = "Password123",
                rol = RolUsuario.JEFE_OPERACIONES,
                telefono = "+56 9 8123 4567",
                zonaOperativa = "Biobío"
            )
        } returns OperacionCuentaResult.Exitoso(usuarioCreado, "Cuenta registrada correctamente")

        val vm = AuthViewModel(preferencias, remoto)
        vm.onRegistroNombreChange("Camila Rojas")
        vm.onRegistroEmailChange("camila.rojas@operaciones.biosur.cl")
        vm.onRegistroPasswordChange("Password123")
        vm.onRegistroConfirmarPasswordChange("Password123")
        vm.onRegistroTelefonoChange("+56 9 8123 4567")
        vm.onRegistroZonaChange("Biobío")

        vm.registrarUsuario()

        val estado = vm.registroState.value
        assertTrue(estado.registroExitoso)
        assertFalse(estado.isLoading)
        assertNull(estado.errorGeneral)
        assertEquals("camila.rojas@operaciones.biosur.cl", vm.uiState.value.email)
    }

    @Test
    fun registrarUsuario_rolSuperiorAlDominio_bloqueaSinLlamarAlServidor() {
        val vm = AuthViewModel(preferencias, remoto)
        vm.onRegistroNombreChange("Operario Ambicioso")
        vm.onRegistroEmailChange("juan@biosur.cl")
        vm.onRegistroRolChange(RolUsuario.ADMINISTRADOR)
        vm.onRegistroPasswordChange("Password123")
        vm.onRegistroConfirmarPasswordChange("Password123")

        vm.registrarUsuario()

        assertFalse(vm.registroState.value.registroExitoso)
        assertNotNull(vm.registroState.value.errorRol)
        coVerify(exactly = 0) { remoto.registrarUsuario(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun registrarUsuario_passwordDebilYNoCoincide_muestraErroresDeValidacion() {
        val vm = AuthViewModel(preferencias, remoto)
        vm.onRegistroNombreChange("Ana")
        vm.onRegistroEmailChange("ana@biosur.cl")
        vm.onRegistroPasswordChange("abc")
        vm.onRegistroConfirmarPasswordChange("xyz")

        vm.registrarUsuario()

        assertNotNull(vm.registroState.value.errorPassword)
        assertNotNull(vm.registroState.value.errorConfirmarPassword)
        coVerify(exactly = 0) { remoto.registrarUsuario(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun registrarUsuario_correoDuplicadoEnServidor_muestraErrorGeneral() {
        coEvery {
            remoto.registrarUsuario(any(), any(), any(), any(), any(), any())
        } returns OperacionCuentaResult.Error("Ya existe una cuenta registrada")

        val vm = AuthViewModel(preferencias, remoto)
        vm.onRegistroNombreChange("Camila Rojas")
        vm.onRegistroEmailChange("camila@biosur.cl")
        vm.onRegistroPasswordChange("Password123")
        vm.onRegistroConfirmarPasswordChange("Password123")

        vm.registrarUsuario()

        assertFalse(vm.registroState.value.registroExitoso)
        assertEquals("Ya existe una cuenta registrada", vm.registroState.value.errorGeneral)
    }

    // ---- RECUPERAR CONTRASEÑA ----

    @Test
    fun recuperarPassword_datosValidos_restableceYPrellenaCorreoEnLogin() {
        coEvery {
            remoto.recuperarPassword(emailValido, "NuevaClave1", "NuevaClave1")
        } returns OperacionCuentaResult.Exitoso(mensaje = "Contraseña restablecida correctamente")

        val vm = AuthViewModel(preferencias, remoto)
        vm.onRecuperarEmailChange(emailValido)
        vm.onRecuperarNuevaPasswordChange("NuevaClave1")
        vm.onRecuperarConfirmarPasswordChange("NuevaClave1")

        vm.recuperarPassword()

        val estado = vm.recuperarState.value
        assertTrue(estado.recuperacionExitosa)
        assertEquals("Contraseña restablecida correctamente", estado.mensajeExito)
        assertEquals(emailValido, vm.uiState.value.email)
    }

    @Test
    fun recuperarPassword_contrasenasNoCoinciden_bloqueaSinConsultarServidor() {
        val vm = AuthViewModel(preferencias, remoto)
        vm.onRecuperarEmailChange(emailValido)
        vm.onRecuperarNuevaPasswordChange("NuevaClave1")
        vm.onRecuperarConfirmarPasswordChange("OtraClave2")

        vm.recuperarPassword()

        assertFalse(vm.recuperarState.value.recuperacionExitosa)
        assertNotNull(vm.recuperarState.value.errorConfirmarPassword)
        coVerify(exactly = 0) { remoto.recuperarPassword(any(), any(), any()) }
    }

    @Test
    fun recuperarPassword_sinConexion_muestraErrorGeneral() {
        coEvery { remoto.recuperarPassword(any(), any(), any()) } returns OperacionCuentaResult.SinConexion

        val vm = AuthViewModel(preferencias, remoto)
        vm.onRecuperarEmailChange(emailValido)
        vm.onRecuperarNuevaPasswordChange("NuevaClave1")
        vm.onRecuperarConfirmarPasswordChange("NuevaClave1")

        vm.recuperarPassword()

        assertFalse(vm.recuperarState.value.recuperacionExitosa)
        assertNotNull(vm.recuperarState.value.errorGeneral)
    }

    // ---- ACTUALIZAR PERFIL ----

    @Test
    fun cargarPerfilActual_precargaDatosDelUsuarioAutenticado() {
        val vm = AuthViewModel(preferencias)
        vm.ingresar()

        vm.cargarPerfilActual()

        assertEquals(emailValido, vm.perfilState.value.email)
        assertEquals("Fernando Barra", vm.perfilState.value.nombre)
        assertEquals(RolUsuario.SUPERVISOR_TERRENO, vm.perfilState.value.rol)
    }

    @Test
    fun actualizarPerfil_servidorAcepta_actualizaSesionActivaYInvocaCallback() {
        val usuarioActualizado = Usuario(
            email = emailValido,
            nombre = "Fernando Barra Muñoz",
            rol = RolUsuario.SUPERVISOR_TERRENO,
            telefono = "+56 9 8123 4567",
            zonaOperativa = "Nacimiento"
        )
        coEvery { remoto.login(any(), any(), any()) } returns LoginRemotoResult.SinConexion
        coEvery {
            remoto.actualizarPerfil(emailValido, "Fernando Barra Muñoz", "+56 9 8123 4567", "Nacimiento")
        } returns OperacionCuentaResult.Exitoso(usuarioActualizado, "Perfil actualizado correctamente")

        val vm = AuthViewModel(preferencias, remoto)
        vm.ingresar()
        vm.cargarPerfilActual()
        vm.onPerfilNombreChange("Fernando Barra Muñoz")
        vm.onPerfilTelefonoChange("+56 9 8123 4567")
        vm.onPerfilZonaChange("Nacimiento")

        var nombreCallback: String? = null
        vm.actualizarPerfil { nombreCallback = it.nombre }

        assertTrue(vm.perfilState.value.guardadoExitoso)
        assertEquals("Fernando Barra Muñoz", vm.uiState.value.usuarioAutenticado?.nombre)
        assertEquals("+56 9 8123 4567", vm.uiState.value.usuarioAutenticado?.telefono)
        assertEquals("Fernando Barra Muñoz", nombreCallback)
    }

    @Test
    fun actualizarPerfil_sinConexion_guardaEnModoLocal() {
        coEvery { remoto.login(any(), any(), any()) } returns LoginRemotoResult.SinConexion
        coEvery { remoto.actualizarPerfil(any(), any(), any(), any()) } returns OperacionCuentaResult.SinConexion

        val vm = AuthViewModel(preferencias, remoto)
        vm.ingresar()
        vm.cargarPerfilActual()
        vm.onPerfilNombreChange("Fernando Local")

        vm.actualizarPerfil()

        assertTrue(vm.perfilState.value.guardadoExitoso)
        assertEquals("Fernando Local", vm.uiState.value.usuarioAutenticado?.nombre)
    }

    @Test
    fun actualizarPerfil_nombreCortoYTelefonoInvalido_muestraErroresYNoLlamaServidor() {
        val vm = AuthViewModel(preferencias, remoto)
        coEvery { remoto.login(any(), any(), any()) } returns LoginRemotoResult.SinConexion
        vm.ingresar()
        vm.cargarPerfilActual()
        vm.onPerfilNombreChange("Fe")
        vm.onPerfilTelefonoChange("abc")

        vm.actualizarPerfil()

        assertFalse(vm.perfilState.value.guardadoExitoso)
        assertNotNull(vm.perfilState.value.errorNombre)
        assertNotNull(vm.perfilState.value.errorTelefono)
        coVerify(exactly = 0) { remoto.actualizarPerfil(any(), any(), any(), any()) }
    }

    @Test
    fun actualizarPerfil_errorDelServidor_mantieneGuardadoEnFalse() {
        coEvery { remoto.login(any(), any(), any()) } returns LoginRemotoResult.SinConexion
        coEvery {
            remoto.actualizarPerfil(any(), any(), any(), any())
        } returns OperacionCuentaResult.Error("Cuenta desactivada")

        val vm = AuthViewModel(preferencias, remoto)
        vm.ingresar()
        vm.cargarPerfilActual()
        vm.onPerfilNombreChange("Fernando Barra Muñoz")

        vm.actualizarPerfil()

        assertFalse(vm.perfilState.value.guardadoExitoso)
        assertEquals("Cuenta desactivada", vm.perfilState.value.errorGeneral)
    }
}