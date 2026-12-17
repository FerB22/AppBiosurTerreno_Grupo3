package com.example.appinventario.repository

import com.example.appinventario.data.remote.ActualizarPerfilRequestDto
import com.example.appinventario.data.remote.LoginRequestDto
import com.example.appinventario.data.remote.RecuperarPasswordRequestDto
import com.example.appinventario.data.remote.RegistroUsuarioRequestDto
import com.example.appinventario.data.remote.UsuarioApiService
import com.example.appinventario.data.remote.UsuarioDto
import com.example.appinventario.model.RolUsuario
import com.example.appinventario.model.Usuario
import retrofit2.HttpException
import java.io.IOException

/** Resultado del intento de autenticación contra el microservicio ms-usuarios. */
sealed class LoginRemotoResult {
    data class Exitoso(val usuario: Usuario) : LoginRemotoResult()
    data class Rechazado(val mensaje: String) : LoginRemotoResult()
    data object SinConexion : LoginRemotoResult()
}

/** Resultado para operaciones de cuenta: registro, recuperación de contraseña y perfil. */
sealed class OperacionCuentaResult {
    data class Exitoso(
        val usuario: Usuario? = null,
        val mensaje: String = "Operación completada correctamente"
    ) : OperacionCuentaResult()

    data class Error(val mensaje: String) : OperacionCuentaResult()
    data object SinConexion : OperacionCuentaResult()
}

class UsuarioRemoteRepository(
    private val api: UsuarioApiService
) {

    suspend fun login(
        email: String,
        nombre: String?,
        password: String? = null
    ): LoginRemotoResult {
        return try {
            val dto = api.login(LoginRequestDto(email = email, nombre = nombre, password = password))
            val usuario = dto.toDomainOrNull()
                ?: return LoginRemotoResult.Rechazado("El servidor devolvió un rol no reconocido")
            LoginRemotoResult.Exitoso(usuario)
        } catch (e: HttpException) {
            if (e.code() >= 500) {
                LoginRemotoResult.SinConexion
            } else {
                val detalle = extraerMensajeError(e) ?: when (e.code()) {
                    401 -> "Credenciales incorrectas"
                    403 -> "Acceso denegado por el servidor corporativo"
                    else -> "No fue posible autenticar la cuenta (HTTP ${e.code()})"
                }
                LoginRemotoResult.Rechazado(detalle)
            }
        } catch (_: IOException) {
            LoginRemotoResult.SinConexion
        }
    }

    suspend fun registrarUsuario(
        email: String,
        nombre: String,
        password: String,
        rol: RolUsuario,
        telefono: String? = null,
        zonaOperativa: String? = null
    ): OperacionCuentaResult {
        return try {
            val dto = api.registrar(
                RegistroUsuarioRequestDto(
                    email = email,
                    nombre = nombre,
                    password = password,
                    rol = rol.name,
                    telefono = telefono,
                    zonaOperativa = zonaOperativa
                )
            )
            val usuario = dto.toDomainOrNull()
                ?: return OperacionCuentaResult.Error("El servidor devolvió un rol no reconocido")
            OperacionCuentaResult.Exitoso(
                usuario = usuario,
                mensaje = "Cuenta corporativa registrada correctamente"
            )
        } catch (e: HttpException) {
            if (e.code() >= 500) {
                OperacionCuentaResult.SinConexion
            } else {
                val detalle = extraerMensajeError(e) ?: when (e.code()) {
                    409 -> "Ya existe una cuenta registrada con ese correo"
                    403 -> "El dominio o rol solicitado no está autorizado"
                    else -> "Datos de registro inválidos (HTTP ${e.code()})"
                }
                OperacionCuentaResult.Error(detalle)
            }
        } catch (_: IOException) {
            OperacionCuentaResult.SinConexion
        }
    }

    suspend fun recuperarPassword(
        email: String,
        nuevaPassword: String,
        confirmarPassword: String
    ): OperacionCuentaResult {
        return try {
            val respuesta = api.recuperarPassword(
                RecuperarPasswordRequestDto(
                    email = email,
                    nuevaPassword = nuevaPassword,
                    confirmarPassword = confirmarPassword
                )
            )
            OperacionCuentaResult.Exitoso(
                usuario = null,
                mensaje = respuesta.mensaje
            )
        } catch (e: HttpException) {
            if (e.code() >= 500) {
                OperacionCuentaResult.SinConexion
            } else {
                val detalle = extraerMensajeError(e) ?: when (e.code()) {
                    404 -> "No existe una cuenta registrada con ese correo"
                    403 -> "La cuenta corporativa se encuentra desactivada"
                    else -> "No fue posible restablecer la contraseña (HTTP ${e.code()})"
                }
                OperacionCuentaResult.Error(detalle)
            }
        } catch (_: IOException) {
            OperacionCuentaResult.SinConexion
        }
    }

    suspend fun actualizarPerfil(
        email: String,
        nombre: String,
        telefono: String? = null,
        zonaOperativa: String? = null
    ): OperacionCuentaResult {
        return try {
            val dto = api.actualizarPerfil(
                ActualizarPerfilRequestDto(
                    email = email,
                    nombre = nombre,
                    telefono = telefono,
                    zonaOperativa = zonaOperativa
                )
            )
            val usuario = dto.toDomainOrNull()
                ?: return OperacionCuentaResult.Error("El servidor devolvió un rol no reconocido")
            OperacionCuentaResult.Exitoso(
                usuario = usuario,
                mensaje = "Perfil actualizado correctamente"
            )
        } catch (e: HttpException) {
            if (e.code() >= 500) {
                OperacionCuentaResult.SinConexion
            } else {
                val detalle = extraerMensajeError(e) ?: when (e.code()) {
                    403 -> "La cuenta corporativa se encuentra desactivada"
                    404 -> "No existe una cuenta registrada con ese correo"
                    else -> "No fue posible actualizar el perfil (HTTP ${e.code()})"
                }
                OperacionCuentaResult.Error(detalle)
            }
        } catch (_: IOException) {
            OperacionCuentaResult.SinConexion
        }
    }

    private fun UsuarioDto.toDomainOrNull(): Usuario? {
        val rolDominio = RolUsuario.entries.firstOrNull { it.name == rol } ?: return null
        return Usuario(
            email = email,
            nombre = nombre,
            rol = rolDominio,
            telefono = telefono,
            zonaOperativa = zonaOperativa
        )
    }

    private fun extraerMensajeError(e: HttpException): String? {
        val cuerpo = runCatching { e.response()?.errorBody()?.string() }.getOrNull() ?: return null
        val match = REGEX_ERROR_JSON.find(cuerpo) ?: return null
        return match.groupValues[1].replace("\\\"", "\"").ifBlank { null }
    }

    private companion object {
        private val REGEX_ERROR_JSON = Regex(""""error"\s*:\s*"((?:[^"\\]|\\.)*)"""")
    }
}