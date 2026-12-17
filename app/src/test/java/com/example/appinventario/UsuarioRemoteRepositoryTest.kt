package com.example.appinventario

import com.example.appinventario.data.remote.RecuperarPasswordResponseDto
import com.example.appinventario.data.remote.UsuarioApiService
import com.example.appinventario.data.remote.UsuarioDto
import com.example.appinventario.model.RolUsuario
import com.example.appinventario.repository.LoginRemotoResult
import com.example.appinventario.repository.OperacionCuentaResult
import com.example.appinventario.repository.UsuarioRemoteRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Pruebas de [UsuarioRemoteRepository]: traducción de respuestas HTTP del backend en resultados de dominio. */
class UsuarioRemoteRepositoryTest {

    private lateinit var api: UsuarioApiService
    private lateinit var repositorio: UsuarioRemoteRepository

    @Before
    fun preparar() {
        api = mockk()
        repositorio = UsuarioRemoteRepository(api)
    }

    private fun errorHttp(codigo: Int, cuerpoJson: String = "") =
        HttpException(Response.error<UsuarioDto>(codigo, ResponseBody.create(null, cuerpoJson)))

    // ---- LOGIN ----

    @Test
    fun login_respuestaValida_retornaUsuarioConRolYDatosDePerfil() = runTest {
        coEvery { api.login(any()) } returns UsuarioDto(
            email = "gilda.orellana@administracion.biosur.cl",
            nombre = "Gilda Orellana",
            rol = "ADMINISTRADOR",
            activo = true,
            telefono = "+56 9 8123 4567",
            zonaOperativa = "Nacimiento"
        )

        val resultado = repositorio.login(
            email = "gilda.orellana@administracion.biosur.cl",
            nombre = "Gilda Orellana",
            password = "Password123"
        )

        assertTrue(resultado is LoginRemotoResult.Exitoso)
        val usuario = (resultado as LoginRemotoResult.Exitoso).usuario
        assertEquals(RolUsuario.ADMINISTRADOR, usuario.rol)
        assertEquals("Gilda Orellana", usuario.nombre)
        assertEquals("+56 9 8123 4567", usuario.telefono)
        assertEquals("Nacimiento", usuario.zonaOperativa)
    }

    @Test
    fun login_rolDesconocido_retornaRechazado() = runTest {
        coEvery { api.login(any()) } returns UsuarioDto("a@biosur.cl", "A", "SUPERUSUARIO", true)

        assertTrue(repositorio.login("a@biosur.cl", null) is LoginRemotoResult.Rechazado)
    }

    @Test
    fun login_http403ConJsonError_extraeMensajeDelServidor() = runTest {
        coEvery { api.login(any()) } throws errorHttp(
            403,
            """{"error":"La cuenta corporativa se encuentra desactivada"}"""
        )

        val resultado = repositorio.login("a@biosur.cl", null)

        assertTrue(resultado is LoginRemotoResult.Rechazado)
        assertEquals(
            "La cuenta corporativa se encuentra desactivada",
            (resultado as LoginRemotoResult.Rechazado).mensaje
        )
    }

    @Test
    fun login_http401_retornaRechazado() = runTest {
        coEvery { api.login(any()) } throws errorHttp(401)

        assertTrue(repositorio.login("a@biosur.cl", null) is LoginRemotoResult.Rechazado)
    }

    @Test
    fun login_http500_habilitaRespaldoLocal() = runTest {
        coEvery { api.login(any()) } throws errorHttp(500)

        assertEquals(LoginRemotoResult.SinConexion, repositorio.login("a@biosur.cl", null))
    }

    @Test
    fun login_fallaDeRed_habilitaRespaldoLocal() = runTest {
        coEvery { api.login(any()) } throws IOException("Sin red")

        assertEquals(LoginRemotoResult.SinConexion, repositorio.login("a@biosur.cl", null))
    }

    // ---- REGISTRO DE USUARIO ----

    @Test
    fun registrarUsuario_respuestaValida_retornaExitosoConUsuario() = runTest {
        coEvery { api.registrar(any()) } returns UsuarioDto(
            email = "camila.rojas@operario.biosur.cl",
            nombre = "Camila Rojas",
            rol = "OPERARIO_TERRENO",
            activo = true,
            telefono = "+56 9 7777 8888",
            zonaOperativa = "Los Ángeles"
        )

        val resultado = repositorio.registrarUsuario(
            email = "camila.rojas@operario.biosur.cl",
            nombre = "Camila Rojas",
            password = "Password123",
            rol = RolUsuario.OPERARIO_TERRENO,
            telefono = "+56 9 7777 8888",
            zonaOperativa = "Los Ángeles"
        )

        assertTrue(resultado is OperacionCuentaResult.Exitoso)
        val ok = resultado as OperacionCuentaResult.Exitoso
        assertEquals(RolUsuario.OPERARIO_TERRENO, ok.usuario?.rol)
        assertEquals("Camila Rojas", ok.usuario?.nombre)
    }

    @Test
    fun registrarUsuario_http409Duplicado_retornaErrorConDetalle() = runTest {
        coEvery { api.registrar(any()) } throws errorHttp(
            409,
            """{"error":"Ya existe una cuenta registrada con el correo dup@biosur.cl"}"""
        )

        val resultado = repositorio.registrarUsuario(
            email = "dup@biosur.cl",
            nombre = "Usuario Duplicado",
            password = "Password123",
            rol = RolUsuario.SUPERVISOR_TERRENO
        )

        assertTrue(resultado is OperacionCuentaResult.Error)
        assertEquals(
            "Ya existe una cuenta registrada con el correo dup@biosur.cl",
            (resultado as OperacionCuentaResult.Error).mensaje
        )
    }

    @Test
    fun registrarUsuario_rolDesconocido_retornaError() = runTest {
        coEvery { api.registrar(any()) } returns UsuarioDto("a@biosur.cl", "A", "ROL_INEXISTENTE", true)

        val resultado = repositorio.registrarUsuario(
            email = "a@biosur.cl",
            nombre = "Usuario Prueba",
            password = "Password123",
            rol = RolUsuario.SUPERVISOR_TERRENO
        )

        assertTrue(resultado is OperacionCuentaResult.Error)
    }

    @Test
    fun registrarUsuario_fallaDeRed_retornaSinConexion() = runTest {
        coEvery { api.registrar(any()) } throws IOException("Timeout")

        val resultado = repositorio.registrarUsuario(
            email = "a@biosur.cl",
            nombre = "Usuario Prueba",
            password = "Password123",
            rol = RolUsuario.SUPERVISOR_TERRENO
        )

        assertEquals(OperacionCuentaResult.SinConexion, resultado)
    }

    // ---- RECUPERAR CONTRASEÑA ----

    @Test
    fun recuperarPassword_respuestaValida_retornaExitosoConMensaje() = runTest {
        coEvery { api.recuperarPassword(any()) } returns RecuperarPasswordResponseDto(
            mensaje = "Contraseña restablecida correctamente",
            email = "fernando.barra@biosur.cl"
        )

        val resultado = repositorio.recuperarPassword(
            email = "fernando.barra@biosur.cl",
            nuevaPassword = "NuevaClave1",
            confirmarPassword = "NuevaClave1"
        )

        assertTrue(resultado is OperacionCuentaResult.Exitoso)
        assertEquals(
            "Contraseña restablecida correctamente",
            (resultado as OperacionCuentaResult.Exitoso).mensaje
        )
    }

    @Test
    fun recuperarPassword_http404_retornaError() = runTest {
        coEvery { api.recuperarPassword(any()) } throws errorHttp(404)

        val resultado = repositorio.recuperarPassword("nadie@biosur.cl", "NuevaClave1", "NuevaClave1")

        assertTrue(resultado is OperacionCuentaResult.Error)
        assertEquals(
            "No existe una cuenta registrada con ese correo",
            (resultado as OperacionCuentaResult.Error).mensaje
        )
    }

    @Test
    fun recuperarPassword_fallaDeRed_retornaSinConexion() = runTest {
        coEvery { api.recuperarPassword(any()) } throws IOException("Sin conexión")

        val resultado = repositorio.recuperarPassword("a@biosur.cl", "NuevaClave1", "NuevaClave1")

        assertEquals(OperacionCuentaResult.SinConexion, resultado)
    }

    // ---- ACTUALIZAR PERFIL ----

    @Test
    fun actualizarPerfil_respuestaValida_retornaUsuarioActualizado() = runTest {
        coEvery { api.actualizarPerfil(any()) } returns UsuarioDto(
            email = "fernando.barra@biosur.cl",
            nombre = "Fernando Barra Muñoz",
            rol = "SUPERVISOR_TERRENO",
            activo = true,
            telefono = "+56 9 9999 0000",
            zonaOperativa = "Biobío Sur"
        )

        val resultado = repositorio.actualizarPerfil(
            email = "fernando.barra@biosur.cl",
            nombre = "Fernando Barra Muñoz",
            telefono = "+56 9 9999 0000",
            zonaOperativa = "Biobío Sur"
        )

        assertTrue(resultado is OperacionCuentaResult.Exitoso)
        val usuario = (resultado as OperacionCuentaResult.Exitoso).usuario
        assertEquals("Fernando Barra Muñoz", usuario?.nombre)
        assertEquals("+56 9 9999 0000", usuario?.telefono)
        assertEquals("Biobío Sur", usuario?.zonaOperativa)
    }

    @Test
    fun actualizarPerfil_http403Desactivado_retornaError() = runTest {
        coEvery { api.actualizarPerfil(any()) } throws errorHttp(403)

        val resultado = repositorio.actualizarPerfil("a@biosur.cl", "Nombre Nuevo")

        assertTrue(resultado is OperacionCuentaResult.Error)
        assertEquals(
            "La cuenta corporativa se encuentra desactivada",
            (resultado as OperacionCuentaResult.Error).mensaje
        )
    }

    @Test
    fun actualizarPerfil_fallaDeRed_retornaSinConexion() = runTest {
        coEvery { api.actualizarPerfil(any()) } throws IOException("Sin red")

        val resultado = repositorio.actualizarPerfil("a@biosur.cl", "Nombre Nuevo")

        assertEquals(OperacionCuentaResult.SinConexion, resultado)
    }
}