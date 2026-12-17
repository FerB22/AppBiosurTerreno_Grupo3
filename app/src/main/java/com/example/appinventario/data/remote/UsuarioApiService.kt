package com.example.appinventario.data.remote

import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.PUT

data class LoginRequestDto(
    val email: String,
    val nombre: String? = null,
    val password: String? = null
)

data class RegistroUsuarioRequestDto(
    val email: String,
    val nombre: String,
    val password: String,
    val rol: String,
    val telefono: String? = null,
    val zonaOperativa: String? = null
)

data class RecuperarPasswordRequestDto(
    val email: String,
    val nuevaPassword: String,
    val confirmarPassword: String
)

data class RecuperarPasswordResponseDto(
    val mensaje: String,
    val email: String? = null
)

data class ActualizarPerfilRequestDto(
    val email: String,
    val nombre: String,
    val telefono: String? = null,
    val zonaOperativa: String? = null
)

data class UsuarioDto(
    val email: String,
    val nombre: String,
    val rol: String,
    val activo: Boolean = true,
    val telefono: String? = null,
    val zonaOperativa: String? = null
)

interface UsuarioApiService {

    @POST("api/usuarios/login")
    suspend fun login(@Body request: LoginRequestDto): UsuarioDto

    @POST("api/usuarios/registro")
    suspend fun registrar(@Body request: RegistroUsuarioRequestDto): UsuarioDto

    @PUT("api/usuarios/recuperar-password")
    suspend fun recuperarPassword(@Body request: RecuperarPasswordRequestDto): RecuperarPasswordResponseDto

    @PUT("api/usuarios/perfil")
    suspend fun actualizarPerfil(@Body request: ActualizarPerfilRequestDto): UsuarioDto
}