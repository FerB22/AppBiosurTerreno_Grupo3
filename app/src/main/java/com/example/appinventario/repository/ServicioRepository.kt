package com.example.appinventario.repository

import com.example.appinventario.data.remote.ServicioApiService
import com.example.appinventario.data.remote.toLocalModel
import com.example.appinventario.data.remote.toRemotoDto
import com.example.appinventario.model.Servicio
import kotlinx.coroutines.flow.Flow

class ServicioRepository(
    private val servicioDao: ServicioDao,
    private val servicioApi: ServicioApiService? = null
) {

    val todosLosServicios: Flow<List<Servicio>> = servicioDao.obtenerTodosLosServicios()

    suspend fun sincronizarDesdeBackend(): Result<Unit> {
        val api = servicioApi ?: return Result.success(Unit)
        return try {
            val respuesta = api.listarTodos()
            if (respuesta.isSuccessful) {
                respuesta.body()?.forEach { dto ->
                    servicioDao.insertarServicio(dto.toLocalModel())
                }
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error HTTP ${respuesta.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun obtenerPorId(id: Long): Servicio? {
        return servicioDao.obtenerServicioPorId(id)
    }

    suspend fun guardarServicio(servicio: Servicio) {
        val servicioAGuardar = try {
            val respuesta = servicioApi?.crear(servicio.toRemotoDto(incluirId = false))
            if (respuesta != null && respuesta.isSuccessful && respuesta.body() != null) {
                respuesta.body()!!.toLocalModel()
            } else {
                servicio
            }
        } catch (_: Exception) {
            servicio
        }
        servicioDao.insertarServicio(servicioAGuardar)
    }

    suspend fun actualizarServicio(servicio: Servicio) {
        try {
            if (servicio.id > 0) {
                servicioApi?.actualizar(servicio.id, servicio.toRemotoDto(incluirId = true))
            }
        } catch (_: Exception) {
            // Respaldo offline: se actualiza localmente en Room
        }
        servicioDao.actualizarServicio(servicio)
    }

    suspend fun eliminarServicio(servicio: Servicio) {
        try {
            if (servicio.id > 0) {
                servicioApi?.eliminar(servicio.id)
            }
        } catch (_: Exception) {
            // Respaldo offline: se elimina localmente en Room
        }
        servicioDao.eliminarServicio(servicio)
    }
}