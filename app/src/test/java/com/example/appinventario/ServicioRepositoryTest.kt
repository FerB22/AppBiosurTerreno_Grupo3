package com.example.appinventario

import com.example.appinventario.data.remote.ServicioApiService
import com.example.appinventario.data.remote.toRemotoDto
import com.example.appinventario.model.EstadoServicio
import com.example.appinventario.model.Servicio
import com.example.appinventario.model.TipoServicio
import com.example.appinventario.repository.ServicioDao
import com.example.appinventario.repository.ServicioRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType
import okhttp3.ResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException

/**
 * Pruebas unitarias de [ServicioRepository]: valida persistencia local (Room DAO)
 * e integración remota con `ms-servicios` ([ServicioApiService]) más respaldo offline-first.
 */
class ServicioRepositoryTest {

    private lateinit var dao: ServicioDao
    private lateinit var api: ServicioApiService
    private lateinit var repositorioOffline: ServicioRepository
    private lateinit var repositorioRemoto: ServicioRepository

    private val servicio = Servicio(
        id = 1,
        fecha = "25/11/2026",
        horaInicio = "08:00",
        horaTermino = "12:00",
        supervisor = "Fernando Barra Muñoz",
        tipoServicio = TipoServicio.FOSA_SEPTICA,
        descripcion = "Limpieza integral de fosa séptica",
        horasTrabajadas = 4.0,
        costoEstimado = 175000.0,
        estado = EstadoServicio.FINALIZADO
    )

    @Before
    fun preparar() {
        dao = mockk(relaxed = true)
        api = mockk(relaxed = true)
        every { dao.obtenerTodosLosServicios() } returns flowOf(listOf(servicio))
        repositorioOffline = ServicioRepository(dao)
        repositorioRemoto = ServicioRepository(dao, api)
    }

    @Test
    fun todosLosServicios_emiteLaListaDelDao() = runTest {
        assertEquals(listOf(servicio), repositorioOffline.todosLosServicios.first())
    }

    @Test
    fun obtenerPorId_devuelveElServicioDelDao() = runTest {
        coEvery { dao.obtenerServicioPorId(1) } returns servicio

        assertEquals(servicio, repositorioOffline.obtenerPorId(1))
    }

    @Test
    fun obtenerPorId_inexistente_devuelveNulo() = runTest {
        coEvery { dao.obtenerServicioPorId(99) } returns null

        assertNull(repositorioOffline.obtenerPorId(99))
    }

    @Test
    fun guardarServicio_sinApi_insertaEnElDao() = runTest {
        repositorioOffline.guardarServicio(servicio)

        coVerify(exactly = 1) { dao.insertarServicio(servicio) }
    }

    @Test
    fun guardarServicio_conApiExitosa_guardaRespuestaRemotaEnDao() = runTest {
        val dtoRemoto = servicio.copy(id = 42).toRemotoDto(incluirId = true)
        coEvery { api.crear(any()) } returns Response.success(dtoRemoto)

        repositorioRemoto.guardarServicio(servicio.copy(id = 0))

        coVerify(exactly = 1) { api.crear(any()) }
        coVerify(exactly = 1) { dao.insertarServicio(match { it.id == 42L }) }
    }

    @Test
    fun guardarServicio_cuandoFallaRed_respaldaLocalmenteEnDao() = runTest {
        coEvery { api.crear(any()) } throws IOException("Sin conexión")

        repositorioRemoto.guardarServicio(servicio)

        coVerify(exactly = 1) { dao.insertarServicio(servicio) }
    }

    @Test
    fun actualizarServicio_conApi_actualizaRemotoYLocal() = runTest {
        coEvery { api.actualizar(1, any()) } returns Response.success(servicio.toRemotoDto(incluirId = true))

        repositorioRemoto.actualizarServicio(servicio)

        coVerify(exactly = 1) { api.actualizar(1, any()) }
        coVerify(exactly = 1) { dao.actualizarServicio(servicio) }
    }

    @Test
    fun eliminarServicio_conApi_eliminaRemotoYLocal() = runTest {
        coEvery { api.eliminar(1) } returns Response.success(Unit)

        repositorioRemoto.eliminarServicio(servicio)

        coVerify(exactly = 1) { api.eliminar(1) }
        coVerify(exactly = 1) { dao.eliminarServicio(servicio) }
    }

    @Test
    fun sincronizarDesdeBackend_exitoso_insertaServiciosEnDao() = runTest {
        val listaRemota = listOf(servicio.toRemotoDto(incluirId = true))
        coEvery { api.listarTodos() } returns Response.success(listaRemota)

        val resultado = repositorioRemoto.sincronizarDesdeBackend()

        assertTrue(resultado.isSuccess)
        coVerify(exactly = 1) { dao.insertarServicio(match { it.id == 1L }) }
    }

    @Test
    fun sincronizarDesdeBackend_errorHttp_retornaFailure() = runTest {
        val errorBody = ResponseBody.create(MediaType.parse("text/plain"), "Error interno")
        coEvery { api.listarTodos() } returns Response.error(500, errorBody)

        val resultado = repositorioRemoto.sincronizarDesdeBackend()

        assertTrue(resultado.isFailure)
        coVerify(exactly = 0) { dao.insertarServicio(any()) }
    }

    @Test
    fun sincronizarDesdeBackend_excepcionRed_retornaFailure() = runTest {
        coEvery { api.listarTodos() } throws IOException("Timeout")

        val resultado = repositorioRemoto.sincronizarDesdeBackend()

        assertTrue(resultado.isFailure)
    }
}
