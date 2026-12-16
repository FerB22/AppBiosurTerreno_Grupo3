package com.example.appinventario

import com.example.appinventario.model.CatalogoRecursosBiosur
import com.example.appinventario.model.RecursoEquipo
import com.example.appinventario.model.RecursoMaterial
import com.example.appinventario.model.RecursoOperativo
import com.example.appinventario.model.RecursoPersonal
import com.example.appinventario.model.RolUsuario
import com.example.appinventario.repository.ServicioRepository
import com.example.appinventario.util.AuthSecurityValidator
import com.example.appinventario.util.ValidacionCredencialesResult
import com.example.appinventario.viewmodel.ServicioViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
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
 * Pruebas unitarias de las nuevas capacidades del EFT:
 * 1) 4 roles corporativos con privilegios diferenciados.
 * 2) Herencia y polimorfismo en la jerarquía [RecursoOperativo].
 * 3) Gestión y validación de tipos de faena sanitaria personalizados.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EftNuevasFuncionalidadesTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun rolesCorporativos_cuatroDominiosAsignanPrivilegiosDiferenciados() {
        val operario = AuthSecurityValidator.validarEmail("juan@operario.biosur.cl") as ValidacionCredencialesResult.Exitoso
        val supervisor = AuthSecurityValidator.validarEmail("f.barra@biosur.cl") as ValidacionCredencialesResult.Exitoso
        val jefe = AuthSecurityValidator.validarEmail("carlos@operaciones.biosur.cl") as ValidacionCredencialesResult.Exitoso
        val admin = AuthSecurityValidator.validarEmail("gerencia@administracion.biosur.cl") as ValidacionCredencialesResult.Exitoso

        assertEquals(RolUsuario.OPERARIO_TERRENO, operario.rol)
        assertFalse(operario.rol.puedeCambiarEstado)
        assertFalse(operario.rol.puedeGestionarTiposFaena)
        assertFalse(operario.rol.puedeEliminarOrden)

        assertEquals(RolUsuario.SUPERVISOR_TERRENO, supervisor.rol)
        assertTrue(supervisor.rol.puedeCambiarEstado)
        assertFalse(supervisor.rol.puedeGestionarTiposFaena)

        assertEquals(RolUsuario.JEFE_OPERACIONES, jefe.rol)
        assertTrue(jefe.rol.puedeGestionarTiposFaena)
        assertTrue(jefe.rol.puedeGenerarPdf)
        assertFalse(jefe.rol.puedeEliminarOrden)

        assertEquals(RolUsuario.ADMINISTRADOR, admin.rol)
        assertTrue(admin.rol.puedeEliminarOrden)
    }

    @Test
    fun polimorfismoRecursos_calculaCostoSegunSubclaseYHoras() {
        val recursos: List<RecursoOperativo> = listOf(
            RecursoPersonal("P1", "Cuadrilla", 45000.0, recargoHoraExtraClp = 8000.0),
            RecursoEquipo("E1", "Camión", 120000.0, costoMantencionBaseClp = 10000.0),
            RecursoMaterial("M1", "Químicos", 35000.0)
        )

        // Con 10 horas: Personal suma 2 horas extra (16 000 CLP), Equipo suma mantención (10 000 CLP), Material es fijo
        val costos = recursos.map { it.calcularCosto(horasFaena = 10.0) }
        assertEquals(61000.0, costos[0], 0.01)
        assertEquals(130000.0, costos[1], 0.01)
        assertEquals(35000.0, costos[2], 0.01)
        assertTrue(recursos[0].resumenTecnico().contains("personal calificado"))
        assertTrue(CatalogoRecursosBiosur.calcularTotal(setOf("PER_CUADRILLA", "MAT_QUIMICOS")) == 80000.0)
    }

    @Test
    fun tiposFaenaPersonalizados_validaVacioDuplicadoYGuardaCorrectamente() {
        val repo = mockk<ServicioRepository>(relaxed = true)
        every { repo.todosLosServicios } returns flowOf(emptyList())
        val vm = ServicioViewModel(repo)

        assertNotNull(vm.agregarTipoFaenaPersonalizado("   "))
        assertNotNull(vm.agregarTipoFaenaPersonalizado("ab"))
        assertNotNull(vm.agregarTipoFaenaPersonalizado("Limpieza de fosa séptica"))

        val errorValido = vm.agregarTipoFaenaPersonalizado("Inspección de cámara")
        assertNull(errorValido)
        assertEquals("Inspección de cámara", vm.formularioState.value.tipoPersonalizadoSeleccionado)
        assertNotNull(vm.agregarTipoFaenaPersonalizado("inspección de cámara"))
    }
}
