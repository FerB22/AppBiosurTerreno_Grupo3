package com.example.appinventario.data.remote

import com.example.appinventario.model.EstadoServicio
import com.example.appinventario.model.Servicio
import com.example.appinventario.model.TipoServicio
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

data class ServicioRemotoDto(
    val id: Long? = null,
    val fecha: String,
    val horaInicio: String,
    val horaTermino: String,
    val supervisor: String,
    val tipoServicio: String,
    val descripcion: String,
    val horasTrabajadas: Double,
    val costoEstimado: Double,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val fotoAntesUri: String? = null,
    val fotoDespuesUri: String? = null,
    val estado: String
)

fun Servicio.toRemotoDto(incluirId: Boolean = true): ServicioRemotoDto = ServicioRemotoDto(
    id = if (incluirId && id > 0) id else null,
    fecha = fecha,
    horaInicio = horaInicio,
    horaTermino = horaTermino,
    supervisor = supervisor,
    tipoServicio = tipoServicio.name,
    descripcion = descripcion,
    horasTrabajadas = horasTrabajadas,
    costoEstimado = costoEstimado,
    latitud = latitud,
    longitud = longitud,
    fotoAntesUri = fotoAntesUri,
    fotoDespuesUri = fotoDespuesUri,
    estado = estado.name
)

fun ServicioRemotoDto.toLocalModel(): Servicio = Servicio(
    id = id ?: 0L,
    fecha = fecha,
    horaInicio = horaInicio,
    horaTermino = horaTermino,
    supervisor = supervisor,
    tipoServicio = runCatching { TipoServicio.valueOf(tipoServicio) }.getOrDefault(TipoServicio.FOSA_SEPTICA),
    descripcion = descripcion,
    horasTrabajadas = horasTrabajadas,
    costoEstimado = costoEstimado,
    latitud = latitud,
    longitud = longitud,
    fotoAntesUri = fotoAntesUri,
    fotoDespuesUri = fotoDespuesUri,
    estado = runCatching { EstadoServicio.valueOf(estado) }.getOrDefault(EstadoServicio.FINALIZADO)
)

interface ServicioApiService {

    @GET("api/servicios")
    suspend fun listarTodos(): Response<List<ServicioRemotoDto>>

    @POST("api/servicios")
    suspend fun crear(@Body servicio: ServicioRemotoDto): Response<ServicioRemotoDto>

    @PUT("api/servicios/{id}")
    suspend fun actualizar(
        @Path("id") id: Long,
        @Body servicio: ServicioRemotoDto
    ): Response<ServicioRemotoDto>

    @DELETE("api/servicios/{id}")
    suspend fun eliminar(@Path("id") id: Long): Response<Unit>
}